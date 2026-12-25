package com.bnmit.cafe.controller;

import com.bnmit.cafe.dto.ApiDtos.*;
import com.bnmit.cafe.model.CafeOrder;
import com.bnmit.cafe.model.Student;
import com.bnmit.cafe.security.CurrentUserService;
import com.bnmit.cafe.service.*;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/student")
public class StudentApiController {

    private final CurrentUserService currentUserService;
    private final MenuService menuService;
    private final SlotService slotService;
    private final CartService cartService;
    private final OrderService orderService;
    private final SupportService supportService;
    private final NotificationService notificationService;
    private final QrCodeService qrCodeService;
    private final AuthService authService;
    private final CafeSettingsService settingsService;
    private final CafeClockService clockService;

    public StudentApiController(CurrentUserService currentUserService,
                                MenuService menuService,
                                SlotService slotService,
                                CartService cartService,
                                OrderService orderService,
                                SupportService supportService,
                                NotificationService notificationService,
                                QrCodeService qrCodeService,
                                AuthService authService,
                                CafeSettingsService settingsService,
                                CafeClockService clockService) {
        this.currentUserService = currentUserService;
        this.menuService = menuService;
        this.slotService = slotService;
        this.cartService = cartService;
        this.orderService = orderService;
        this.supportService = supportService;
        this.notificationService = notificationService;
        this.qrCodeService = qrCodeService;
        this.authService = authService;
        this.settingsService = settingsService;
        this.clockService = clockService;
    }

    @GetMapping("/profile")
    public Map<String, Object> profile() {
        Student st = currentUserService.requireStudent();
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("userId", st.getUser().getId());
        map.put("studentId", st.getStudentId());
        map.put("fullName", st.getUser().getFullName());
        map.put("email", st.getUser().getEmail());
        map.put("usn", st.getUsn());
        map.put("department", st.getDepartment());
        map.put("phone", st.getPhone());
        map.put("emailVerified", st.getUser().isEmailVerified());
        map.put("preOrderDaysAhead", settingsService.getInt(CafeSettingsService.KEY_PRE_ORDER_DAYS_AHEAD, 2));
        map.put("today", clockService.today().toString());
        map.put("announcement", settingsService.get(CafeSettingsService.KEY_ANNOUNCEMENT, ""));
        map.put("cafeLocation", settingsService.get(CafeSettingsService.KEY_CAFE_LOCATION, "BNMIT Bengaluru"));
        map.put("cafePhone", settingsService.get(CafeSettingsService.KEY_CAFE_PHONE, ""));
        return map;
    }

    @PutMapping("/profile")
    public Map<String, Object> updateProfile(@RequestBody Map<String, String> body) {
        Student st = currentUserService.requireStudent();
        authService.updateStudentProfile(st, body.get("fullName"), body.get("department"), body.get("phone"));
        return profile();
    }

    @GetMapping("/menus")
    public MenusOverviewResponse menus() {
        return menuService.getMenusOverview(false);
    }

    @GetMapping("/slots")
    public List<TimeSlotDto> slots(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) String menuCode) {
        return slotService.getSlotsForDate(date, menuCode);
    }

    // ---- Cart ----
    @GetMapping("/cart")
    public CartDto getCart() {
        return cartService.getCart(currentUserService.requireStudent());
    }

    @PostMapping("/cart/items")
    public CartDto addToCart(@Valid @RequestBody CartItemRequest req) {
        return cartService.addItem(currentUserService.requireStudent(), req.getFoodId(), req.getQuantity());
    }

    @PutMapping("/cart/items/{foodId}")
    public CartDto updateCartItem(@PathVariable Long foodId, @RequestBody Map<String, Integer> body) {
        int qty = body.getOrDefault("quantity", 1);
        return cartService.updateQuantity(currentUserService.requireStudent(), foodId, qty);
    }

    @DeleteMapping("/cart/items/{foodId}")
    public CartDto removeCartItem(@PathVariable Long foodId) {
        return cartService.removeItem(currentUserService.requireStudent(), foodId);
    }

    @DeleteMapping("/cart")
    public CartDto clearCart() {
        Student st = currentUserService.requireStudent();
        cartService.clearCart(st);
        return cartService.getCart(st);
    }

    // ---- Orders ----
    @PostMapping("/orders")
    public ResponseEntity<OrderDto> placeOrder(@Valid @RequestBody PlaceOrderRequest req) {
        OrderDto created = orderService.placeOrderFromCart(currentUserService.requireStudent(), req);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/orders")
    public List<OrderDto> myOrders() {
        return orderService.getStudentOrders(currentUserService.requireStudent());
    }

    @GetMapping("/orders/{orderId}")
    public OrderDto orderDetail(@PathVariable Long orderId) {
        return orderService.getOrderForStudent(orderId, currentUserService.requireStudent());
    }

    @PostMapping("/orders/{orderId}/cancel")
    public OrderDto cancelOrder(@PathVariable Long orderId, @RequestBody(required = false) Map<String, String> body) {
        String reason = body == null ? "" : body.getOrDefault("reason", "");
        return orderService.cancelByStudent(orderId, currentUserService.requireStudent(), reason);
    }

    @GetMapping(value = "/tokens/{orderId}/qr", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> tokenQr(@PathVariable Long orderId) {
        CafeOrder order = orderService.requireOrderEntityForQr(orderId, currentUserService.requireStudent());
        String payload = order.getToken() == null ? order.getOrderCode() : order.getToken().getQrPayload();
        byte[] png = qrCodeService.generatePng(payload, 240);
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .contentType(MediaType.IMAGE_PNG)
                .body(png);
    }

    // ---- Support Tickets ----
    @GetMapping("/tickets")
    public List<SupportTicketDto> myTickets() {
        return supportService.getStudentTickets(currentUserService.requireStudent());
    }

    @PostMapping("/tickets")
    public ResponseEntity<SupportTicketDto> createTicket(@Valid @RequestBody CreateTicketRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(supportService.createTicket(currentUserService.requireStudent(), req));
    }

    @PostMapping("/tickets/{ticketId}/messages")
    public SupportTicketDto replyTicket(@PathVariable Long ticketId, @Valid @RequestBody TicketMessageRequest req) {
        Student st = currentUserService.requireStudent();
        return supportService.addMessage(ticketId, st.getUser(), null, req.getMessage());
    }

    // ---- Notifications ----
    @GetMapping("/notifications")
    public Map<String, Object> notifications() {
        Long userId = currentUserService.requirePrincipal().getUserId();
        return Map.of(
                "unreadCount", notificationService.getUnreadCount(userId),
                "items", notificationService.getForUser(userId)
        );
    }

    @PostMapping("/notifications/{id}/read")
    public NotificationDto markNotificationRead(@PathVariable Long id) {
        return notificationService.markRead(id, currentUserService.requirePrincipal().getUserId());
    }

    @PostMapping("/notifications/read-all")
    public Map<String, Integer> markAllRead() {
        int count = notificationService.markAllRead(currentUserService.requirePrincipal().getUserId());
        return Map.of("marked", count);
    }
}
