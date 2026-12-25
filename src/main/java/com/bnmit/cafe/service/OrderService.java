package com.bnmit.cafe.service;

import com.bnmit.cafe.dto.ApiDtos.*;
import com.bnmit.cafe.exception.BusinessRuleException;
import com.bnmit.cafe.exception.ResourceNotFoundException;
import com.bnmit.cafe.exception.SlotUnavailableException;
import com.bnmit.cafe.exception.UnauthorizedAccessException;
import com.bnmit.cafe.model.*;
import com.bnmit.cafe.model.enums.*;
import com.bnmit.cafe.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class OrderService {

    private static final DateTimeFormatter ORDER_DATE_KEY = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final CafeOrderRepository orderRepository;
    private final CartItemRepository cartItemRepository;
    private final FoodItemRepository foodItemRepository;
    private final TimeSlotRepository slotRepository;
    private final OrderTokenRepository tokenRepository;
    private final MenuService menuService;
    private final CafeSettingsService settingsService;
    private final CafeClockService clockService;
    private final NotificationService notificationService;

    public OrderService(CafeOrderRepository orderRepository,
                        CartItemRepository cartItemRepository,
                        FoodItemRepository foodItemRepository,
                        TimeSlotRepository slotRepository,
                        OrderTokenRepository tokenRepository,
                        MenuService menuService,
                        CafeSettingsService settingsService,
                        CafeClockService clockService,
                        NotificationService notificationService) {
        this.orderRepository = orderRepository;
        this.cartItemRepository = cartItemRepository;
        this.foodItemRepository = foodItemRepository;
        this.slotRepository = slotRepository;
        this.tokenRepository = tokenRepository;
        this.menuService = menuService;
        this.settingsService = settingsService;
        this.clockService = clockService;
        this.notificationService = notificationService;
    }

    /**
     * Places an order from the student's persistent cart.
     * Transaction-safe (BR-12): acquires a PESSIMISTIC_WRITE lock on the target TimeSlot row
     * so concurrent requests never overbook capacity or issue duplicate tokens.
     */
    @Transactional
    public OrderDto placeOrderFromCart(Student student, PlaceOrderRequest req) {
        List<CartItem> cartItems = cartItemRepository.findByStudentStudentIdOrderByCartItemIdAsc(student.getStudentId());
        if (cartItems.isEmpty()) {
            throw new BusinessRuleException("Your cart is empty. Add food items before placing an order.");
        }

        // Convert to (foodId -> quantity) and delegate to shared transaction-safe placement logic
        Map<Long, Integer> itemsMap = new LinkedHashMap<>();
        for (CartItem ci : cartItems) {
            itemsMap.put(ci.getFoodItem().getFoodId(), ci.getQuantity());
        }

        OrderDto dto = placeOrderInternal(student, req.getSlotId(), itemsMap,
                req.getPaymentMethod() == null ? PaymentMethod.PAY_AT_COUNTER : req.getPaymentMethod(),
                req.getSpecialInstructions());

        cartItemRepository.deleteByStudentStudentId(student.getStudentId());
        return dto;
    }

    /**
     * Reusable transaction-safe placement method (also exercised directly by concurrency tests).
     */
    @Transactional
    public OrderDto placeOrderInternal(Student student, Long slotId, Map<Long, Integer> foodQuantities,
                                       PaymentMethod paymentMethod, String specialInstructions) {
        if (foodQuantities == null || foodQuantities.isEmpty()) {
            throw new BusinessRuleException("Order must contain at least one food item.");
        }

        LocalDateTime now = clockService.now();

        // BR-12: Lock slot row for update to guarantee atomic capacity reservation & token sequencing
        TimeSlot slot = slotRepository.findByIdForUpdate(slotId)
                .orElseThrow(() -> new ResourceNotFoundException("Selected pickup slot not found."));

        if (!slot.isActive() || !slot.getMenu().isEnabled()) {
            throw new SlotUnavailableException("This pickup slot is currently disabled.");
        }
        // BR-02: Enforce ordering deadline
        if (now.isAfter(slot.getOrderDeadline())) {
            throw new SlotUnavailableException("Ordering deadline has passed for this pickup slot.");
        }
        // BR-03: Enforce capacity
        if (slot.getReservedCount() >= slot.getCapacity()) {
            throw new SlotUnavailableException("This pickup slot is full. Please choose another time slot.");
        }

        // Determine order type: immediate if placing inside/just before the active window today, otherwise pre-order
        LocalDateTime slotStart = LocalDateTime.of(slot.getServiceDate(), slot.getStartTime());
        OrderType orderType = (slot.getServiceDate().equals(now.toLocalDate())
                && !now.isBefore(slotStart.minusMinutes(30)))
                ? OrderType.IMMEDIATE
                : OrderType.PRE_ORDER;

        if (orderType == OrderType.PRE_ORDER && !slot.getMenu().isPreOrderAllowed()) {
            throw new BusinessRuleException("Pre-ordering is disabled for " + slot.getMenu().getMenuName() + ".");
        }

        // BR-01, BR-08, BR-10: Re-validate every food item price, availability, and menu-slot compatibility server-side
        List<OrderItem> builtItems = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (Map.Entry<Long, Integer> entry : foodQuantities.entrySet()) {
            int qty = entry.getValue();
            if (qty < 1 || qty > 30) {
                throw new BusinessRuleException("Invalid quantity requested.");
            }
            FoodItem food = foodItemRepository.findByIdWithMenus(entry.getKey())
                    .orElseThrow(() -> new ResourceNotFoundException("Food item not found."));
            if (food.isDiscontinued() || !food.isAvailability()) {
                throw new BusinessRuleException(food.getName() + " is currently unavailable (BR-01).");
            }
            if (!menuService.isItemCompatibleWithSlotMenu(food, slot.getMenu())) {
                throw new BusinessRuleException(food.getName() + " cannot be ordered for the "
                        + slot.getMenu().getMenuName() + " slot. Choose its matching menu slot or Always-Available Snacks.");
            }
            OrderItem oi = new OrderItem(food, qty);
            builtItems.add(oi);
            total = total.add(oi.getLineTotal());
        }

        // Atomically reserve capacity & increment monotonic token counter (cancelled tokens are NEVER reused)
        slot.setReservedCount(slot.getReservedCount() + 1);
        int tokenSeq = slot.getNextTokenSeq() + 1;
        slot.setNextTokenSeq(tokenSeq);
        slotRepository.save(slot);

        String tokenNumber = String.format("%s%03d", slot.getTokenPrefix(), tokenSeq);
        String uniqueOrderCode = "ORD-" + slot.getServiceDate().format(ORDER_DATE_KEY) + "-"
                + tokenNumber + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();

        CafeOrder order = new CafeOrder();
        order.setOrderCode(uniqueOrderCode);
        order.setStudent(student);
        order.setTimeSlot(slot);
        order.setServiceDate(slot.getServiceDate());
        order.setOrderType(orderType);
        order.setTotalAmount(total);
        order.setStatus(OrderStatus.PENDING_CONFIRMATION);
        order.setSpecialInstructions(specialInstructions == null ? "" : specialInstructions.trim());
        order.setPlacedAt(now);
        order.setUpdatedAt(now);

        for (OrderItem oi : builtItems) {
            order.addItem(oi);
        }

        order = orderRepository.save(order);

        String qrPayload = "BNMIT|" + uniqueOrderCode + "|" + tokenNumber + "|" + slot.getServiceDate();
        OrderToken token = new OrderToken(order, slot, tokenNumber, qrPayload, now);
        tokenRepository.save(token);
        order.setToken(token);

        PaymentStatus initialPaymentStatus = paymentMethod == PaymentMethod.PAY_AT_COUNTER
                ? PaymentStatus.PENDING
                : PaymentStatus.PAID;
        String txRef = paymentMethod == PaymentMethod.PAY_AT_COUNTER
                ? "COUNTER-" + tokenNumber
                : "TXN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Payment payment = new Payment(order, total, paymentMethod, initialPaymentStatus, txRef,
                initialPaymentStatus == PaymentStatus.PAID ? now : null);
        order.setPayment(payment);

        order = orderRepository.save(order);
        OrderDto dto = toDto(order, now);

        notificationService.notifyUser(
                student.getUser(),
                "Order Confirmed • Token " + tokenNumber,
                "Your " + orderType.getLabel().toLowerCase() + " order (" + uniqueOrderCode + ") for "
                        + dto.slotWindowDisplay() + " on " + dto.serviceDateDisplay() + " is confirmed.",
                NotificationType.TOKEN,
                order.getOrderId()
        );
        notificationService.notifyStaffAndAdmins(
                "New Order • " + tokenNumber,
                student.getUser().getFullName() + " placed an order (₹" + total + ") for " + dto.slotWindowDisplay() + ".",
                NotificationType.ORDER,
                order.getOrderId()
        );
        notificationService.broadcastStaffOrderUpdate(dto);
        notificationService.broadcastStudentOrderUpdate(student.getStudentId(), dto);

        return dto;
    }

    @Transactional(readOnly = true)
    public List<OrderDto> getStudentOrders(Student student) {
        LocalDateTime now = clockService.now();
        return orderRepository.findDetailedByStudentId(student.getStudentId())
                .stream()
                .map(o -> toDto(o, now))
                .toList();
    }

    @Transactional(readOnly = true)
    public OrderDto getOrderForStudent(Long orderId, Student student) {
        CafeOrder order = orderRepository.findDetailedById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        // BR-05: Strict student ownership check
        if (!order.getStudent().getStudentId().equals(student.getStudentId())) {
            throw new UnauthorizedAccessException("You can only view your own orders (BR-05).");
        }
        return toDto(order, clockService.now());
    }

    @Transactional(readOnly = true)
    public CafeOrder requireOrderEntityForQr(Long orderId, Student studentOrNull) {
        CafeOrder order = orderRepository.findDetailedById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        if (studentOrNull != null && !order.getStudent().getStudentId().equals(studentOrNull.getStudentId())) {
            throw new UnauthorizedAccessException("You can only access your own pickup token QR code.");
        }
        return order;
    }

    @Transactional
    public OrderDto cancelByStudent(Long orderId, Student student, String reason) {
        CafeOrder order = orderRepository.findDetailedById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        if (!order.getStudent().getStudentId().equals(student.getStudentId())) {
            throw new UnauthorizedAccessException("You can only cancel your own orders.");
        }
        LocalDateTime now = clockService.now();
        if (!isCancellableByStudent(order, now)) {
            throw new BusinessRuleException("This order can no longer be cancelled (preparation started or cutoff window passed).");
        }

        // Release slot capacity atomically under lock WITHOUT ever reusing the token number
        TimeSlot slot = slotRepository.findByIdForUpdate(order.getTimeSlot().getSlotId())
                .orElse(order.getTimeSlot());
        if (slot.getReservedCount() > 0) {
            slot.setReservedCount(slot.getReservedCount() - 1);
            slotRepository.save(slot);
        }

        order.setStatus(OrderStatus.CANCELLED);
        order.setCancellationReason(reason == null || reason.isBlank() ? "Cancelled by student" : reason.trim());
        order.setCancelledAt(now);
        if (order.getPayment() != null && order.getPayment().getPaymentStatus() == PaymentStatus.PAID) {
            order.getPayment().setPaymentStatus(PaymentStatus.REFUND_PENDING);
        }
        order = orderRepository.save(order);
        OrderDto dto = toDto(order, now);

        notificationService.notifyUser(
                student.getUser(),
                "Order Cancelled • " + dto.tokenNumber(),
                "Your order " + dto.orderCode() + " has been cancelled. Reserved slot capacity has been released.",
                NotificationType.CANCELLATION,
                order.getOrderId()
        );
        notificationService.notifyStaffAndAdmins(
                "Order Cancelled • " + dto.tokenNumber(),
                student.getUser().getFullName() + " cancelled order " + dto.orderCode() + ".",
                NotificationType.CANCELLATION,
                order.getOrderId()
        );
        notificationService.broadcastStaffOrderUpdate(dto);
        notificationService.broadcastStudentOrderUpdate(student.getStudentId(), dto);
        return dto;
    }

    @Transactional
    public OrderDto updateStatusByStaff(Long orderId, OrderStatus nextStatus, String reason) {
        CafeOrder order = orderRepository.findDetailedById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        OrderStatus current = order.getStatus();

        // BR-09: Cancelled/rejected orders must not be prepared
        if (current == OrderStatus.CANCELLED || current == OrderStatus.REJECTED) {
            throw new BusinessRuleException("Cannot update a " + current.getLabel().toLowerCase() + " order (BR-09).");
        }
        if (!current.canTransitionTo(nextStatus)) {
            throw new BusinessRuleException("Invalid status transition from " + current.getLabel() + " to " + nextStatus.getLabel() + ".");
        }

        LocalDateTime now = clockService.now();
        order.setStatus(nextStatus);
        switch (nextStatus) {
            case ACCEPTED -> order.setAcceptedAt(now);
            case PREPARING -> order.setPreparingAt(now);
            case READY_FOR_PICKUP -> order.setReadyAt(now);
            case COLLECTED -> {
                order.setCollectedAt(now);
                if (order.getPayment() != null && order.getPayment().getPaymentStatus() == PaymentStatus.PENDING) {
                    order.getPayment().setPaymentStatus(PaymentStatus.PAID);
                    order.getPayment().setPaidAt(now);
                }
            }
            case REJECTED -> {
                order.setRejectionReason(reason == null || reason.isBlank() ? "Rejected by cafe staff" : reason.trim());
                order.setCancelledAt(now);
                TimeSlot slot = slotRepository.findByIdForUpdate(order.getTimeSlot().getSlotId())
                        .orElse(order.getTimeSlot());
                if (slot.getReservedCount() > 0) {
                    slot.setReservedCount(slot.getReservedCount() - 1);
                    slotRepository.save(slot);
                }
                if (order.getPayment() != null && order.getPayment().getPaymentStatus() == PaymentStatus.PAID) {
                    order.getPayment().setPaymentStatus(PaymentStatus.REFUND_PENDING);
                }
            }
            case REFUNDED -> {
                if (order.getPayment() != null) {
                    order.getPayment().setPaymentStatus(PaymentStatus.REFUNDED);
                }
            }
            default -> {
            }
        }

        order = orderRepository.save(order);
        OrderDto dto = toDto(order, now);

        String title = switch (nextStatus) {
            case ACCEPTED -> "Order Accepted • " + dto.tokenNumber();
            case PREPARING -> "Preparing Now • " + dto.tokenNumber();
            case READY_FOR_PICKUP -> "Ready for Pickup! • " + dto.tokenNumber();
            case COLLECTED -> "Order Collected • " + dto.tokenNumber();
            case REJECTED -> "Order Rejected • " + dto.tokenNumber();
            default -> "Order Update • " + dto.tokenNumber();
        };
        String message = switch (nextStatus) {
            case ACCEPTED -> "The cafe has accepted your order for " + dto.slotWindowDisplay() + ".";
            case PREPARING -> "Our kitchen has started preparing your food!";
            case READY_FOR_PICKUP -> "Show token " + dto.tokenNumber() + " (or QR code) at the pickup counter.";
            case COLLECTED -> "Enjoy your meal! Thanks for ordering smart at BNMIT Cafe.";
            case REJECTED -> "Reason: " + order.getRejectionReason();
            default -> "Status updated to " + nextStatus.getLabel() + ".";
        };
        notificationService.notifyUser(order.getStudent().getUser(), title, message, NotificationType.STATUS, order.getOrderId());
        notificationService.broadcastStaffOrderUpdate(dto);
        notificationService.broadcastStudentOrderUpdate(order.getStudent().getStudentId(), dto);
        return dto;
    }

    @Transactional(readOnly = true)
    public List<OrderDto> verifyToken(String tokenOrQr, LocalDate date) {
        String trimmed = tokenOrQr == null ? "" : tokenOrQr.trim();
        if (trimmed.isBlank()) {
            throw new BusinessRuleException("Enter a token number or scan a QR payload.");
        }
        LocalDateTime now = clockService.now();
        if (trimmed.startsWith("BNMIT|")) {
            return orderRepository.findByQrPayload(trimmed)
                    .map(o -> List.of(toDto(o, now)))
                    .orElse(List.of());
        }
        return orderRepository.findByTokenNumber(trimmed, date)
                .stream()
                .map(o -> toDto(o, now))
                .toList();
    }

    @Transactional(readOnly = true)
    public StaffDashboardResponse getStaffDashboard(long openTicketsCount) {
        LocalDate today = clockService.today();
        LocalDateTime now = clockService.now();

        List<CafeOrder> allOrders = orderRepository.findAllDetailed();
        List<OrderDto> currentOrders = new ArrayList<>();
        List<OrderDto> upcomingPreOrders = new ArrayList<>();
        List<OrderDto> recentHistory = new ArrayList<>();

        long totalToday = 0;
        long pending = 0;
        long accepted = 0;
        long preparing = 0;
        long ready = 0;
        long collected = 0;

        for (CafeOrder o : allOrders) {
            OrderDto dto = toDto(o, now);
            boolean isToday = o.getServiceDate().equals(today);
            if (isToday) {
                totalToday++;
                switch (o.getStatus()) {
                    case PENDING_CONFIRMATION -> pending++;
                    case ACCEPTED -> accepted++;
                    case PREPARING -> preparing++;
                    case READY_FOR_PICKUP -> ready++;
                    case COLLECTED -> collected++;
                    default -> {
                    }
                }
            }
            if (o.getStatus().isActive()) {
                if (o.getServiceDate().isAfter(today)
                        || (isToday && o.getOrderType() == OrderType.PRE_ORDER
                        && LocalDateTime.of(o.getServiceDate(), o.getTimeSlot().getStartTime()).isAfter(now.plusMinutes(45)))) {
                    upcomingPreOrders.add(dto);
                } else {
                    currentOrders.add(dto);
                }
            } else if (recentHistory.size() < 25) {
                recentHistory.add(dto);
            }
        }

        currentOrders.sort(Comparator.comparing(OrderDto::serviceDate).thenComparing(OrderDto::slotWindowDisplay).thenComparing(OrderDto::tokenNumber));
        upcomingPreOrders.sort(Comparator.comparing(OrderDto::serviceDate).thenComparing(OrderDto::slotWindowDisplay).thenComparing(OrderDto::tokenNumber));

        return new StaffDashboardResponse(
                now.format(CafeClockService.DATE_TIME_FMT),
                totalToday,
                pending,
                accepted,
                preparing,
                ready,
                collected,
                upcomingPreOrders.size(),
                openTicketsCount,
                currentOrders,
                upcomingPreOrders,
                recentHistory
        );
    }

    @Transactional(readOnly = true)
    public List<OrderDto> getAllOrders() {
        LocalDateTime now = clockService.now();
        return orderRepository.findAllDetailed().stream().map(o -> toDto(o, now)).toList();
    }

    public boolean isCancellableByStudent(CafeOrder order, LocalDateTime now) {
        if (order.getStatus() != OrderStatus.PENDING_CONFIRMATION && order.getStatus() != OrderStatus.ACCEPTED) {
            return false;
        }
        int cutoffMinutes = settingsService.getInt(CafeSettingsService.KEY_CANCEL_CUTOFF_MINUTES, 15);
        LocalDateTime slotStart = LocalDateTime.of(order.getServiceDate(), order.getTimeSlot().getStartTime());
        return now.isBefore(slotStart.minusMinutes(cutoffMinutes))
                || order.getStatus() == OrderStatus.PENDING_CONFIRMATION && now.isBefore(order.getPlacedAt().plusMinutes(5));
    }

    public OrderDto toDto(CafeOrder o, LocalDateTime now) {
        List<OrderItemDto> itemDtos = o.getItems().stream()
                .map(i -> new OrderItemDto(
                        i.getFoodItem().getFoodId(),
                        i.getFoodNameSnapshot(),
                        i.getUnitPriceSnapshot(),
                        i.getQuantity(),
                        i.getLineTotal()
                ))
                .toList();

        String tokenNum = o.getToken() == null ? "-" : o.getToken().getTokenNumber();
        String qr = o.getToken() == null ? "" : o.getToken().getQrPayload();
        TimeSlot s = o.getTimeSlot();
        String window = s.getStartTime().format(CafeClockService.TIME_FMT) + " - " + s.getEndTime().format(CafeClockService.TIME_FMT);

        return new OrderDto(
                o.getOrderId(),
                o.getOrderCode(),
                tokenNum,
                qr,
                o.getStudent().getStudentId(),
                o.getStudent().getUser().getFullName(),
                o.getStudent().getUsn(),
                s.getSlotId(),
                s.getMenu().getMenuCode(),
                s.getMenu().getMenuName(),
                o.getServiceDate(),
                o.getServiceDate().format(CafeClockService.DATE_FMT),
                window,
                o.getOrderType().getLabel(),
                o.getTotalAmount(),
                o.getStatus(),
                o.getStatus().getLabel(),
                o.getPayment() == null ? PaymentMethod.PAY_AT_COUNTER : o.getPayment().getPaymentMethod(),
                o.getPayment() == null ? "Pay at Counter" : o.getPayment().getPaymentMethod().getLabel(),
                o.getPayment() == null ? PaymentStatus.PENDING : o.getPayment().getPaymentStatus(),
                o.getPayment() == null ? "" : o.getPayment().getTransactionRef(),
                o.getSpecialInstructions(),
                o.getRejectionReason(),
                o.getCancellationReason(),
                o.getPlacedAt().format(CafeClockService.DATE_TIME_FMT),
                o.getUpdatedAt().format(CafeClockService.DATE_TIME_FMT),
                o.getReadyAt() == null ? null : o.getReadyAt().format(CafeClockService.TIME_FMT),
                o.getCollectedAt() == null ? null : o.getCollectedAt().format(CafeClockService.TIME_FMT),
                isCancellableByStudent(o, now),
                itemDtos
        );
    }
}
