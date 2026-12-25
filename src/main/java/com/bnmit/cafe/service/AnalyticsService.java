package com.bnmit.cafe.service;

import com.bnmit.cafe.dto.ApiDtos.*;
import com.bnmit.cafe.model.CafeOrder;
import com.bnmit.cafe.model.OrderItem;
import com.bnmit.cafe.model.TimeSlot;
import com.bnmit.cafe.model.enums.OrderStatus;
import com.bnmit.cafe.repository.CafeOrderRepository;
import com.bnmit.cafe.repository.StudentRepository;
import com.bnmit.cafe.repository.TimeSlotRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.util.*;

@Service
public class AnalyticsService {

    private final CafeOrderRepository orderRepository;
    private final TimeSlotRepository slotRepository;
    private final StudentRepository studentRepository;
    private final SupportService supportService;
    private final CafeClockService clockService;

    public AnalyticsService(CafeOrderRepository orderRepository,
                            TimeSlotRepository slotRepository,
                            StudentRepository studentRepository,
                            SupportService supportService,
                            CafeClockService clockService) {
        this.orderRepository = orderRepository;
        this.slotRepository = slotRepository;
        this.studentRepository = studentRepository;
        this.supportService = supportService;
        this.clockService = clockService;
    }

    @Transactional(readOnly = true)
    public AnalyticsResponse getAnalytics(int days) {
        int lookback = Math.max(1, Math.min(days, 30));
        LocalDate today = clockService.today();
        LocalDate start = today.minusDays(lookback - 1);

        List<CafeOrder> allOrders = orderRepository.findAllDetailed();

        long totalOrders = allOrders.size();
        long ordersToday = 0;
        BigDecimal totalSales = BigDecimal.ZERO;
        BigDecimal salesToday = BigDecimal.ZERO;
        long pending = 0;
        long active = 0;
        long completed = 0;
        long cancelled = 0;
        long rejected = 0;

        double totalPrepMins = 0;
        long prepSamples = 0;

        Map<String, long[]> itemQtyMap = new HashMap<>();
        Map<String, BigDecimal> itemRevMap = new HashMap<>();
        Map<String, String> itemCatMap = new HashMap<>();

        Map<String, long[]> menuOrderCount = new LinkedHashMap<>();
        Map<String, BigDecimal> menuRevMap = new LinkedHashMap<>();
        Map<String, String> menuCodeMap = new LinkedHashMap<>();

        Map<String, Long> statusBreakdown = new LinkedHashMap<>();
        for (OrderStatus s : OrderStatus.values()) {
            statusBreakdown.put(s.getLabel(), 0L);
        }

        Map<LocalDate, long[]> dailyCounts = new LinkedHashMap<>();
        Map<LocalDate, BigDecimal> dailySales = new LinkedHashMap<>();
        for (LocalDate d = start; !d.isAfter(today); d = d.plusDays(1)) {
            dailyCounts.put(d, new long[]{0});
            dailySales.put(d, BigDecimal.ZERO);
        }

        for (CafeOrder o : allOrders) {
            statusBreakdown.merge(o.getStatus().getLabel(), 1L, Long::sum);
            boolean isValidSale = o.getStatus() != OrderStatus.CANCELLED
                    && o.getStatus() != OrderStatus.REJECTED
                    && o.getStatus() != OrderStatus.REFUNDED;

            if (o.getServiceDate().equals(today)) {
                ordersToday++;
                if (isValidSale) {
                    salesToday = salesToday.add(o.getTotalAmount());
                }
            }
            if (isValidSale) {
                totalSales = totalSales.add(o.getTotalAmount());
                String menuName = o.getTimeSlot().getMenu().getMenuName();
                menuOrderCount.computeIfAbsent(menuName, k -> new long[]{0})[0]++;
                menuRevMap.merge(menuName, o.getTotalAmount(), BigDecimal::add);
                menuCodeMap.putIfAbsent(menuName, o.getTimeSlot().getMenu().getMenuCode());

                for (OrderItem oi : o.getItems()) {
                    String name = oi.getFoodNameSnapshot();
                    itemQtyMap.computeIfAbsent(name, k -> new long[]{0})[0] += oi.getQuantity();
                    itemRevMap.merge(name, oi.getLineTotal(), BigDecimal::add);
                    itemCatMap.putIfAbsent(name, oi.getFoodItem().getCategory().getCategoryName());
                }
            }

            if (dailyCounts.containsKey(o.getServiceDate())) {
                dailyCounts.get(o.getServiceDate())[0]++;
                if (isValidSale) {
                    dailySales.merge(o.getServiceDate(), o.getTotalAmount(), BigDecimal::add);
                }
            }

            switch (o.getStatus()) {
                case PENDING_CONFIRMATION -> {
                    pending++;
                    active++;
                }
                case ACCEPTED, PREPARING, READY_FOR_PICKUP -> active++;
                case COLLECTED -> completed++;
                case CANCELLED, REFUND_PENDING, REFUNDED -> cancelled++;
                case REJECTED -> rejected++;
            }

            if (o.getAcceptedAt() != null && o.getReadyAt() != null) {
                long mins = Duration.between(o.getAcceptedAt(), o.getReadyAt()).toMinutes();
                if (mins >= 0 && mins <= 180) {
                    totalPrepMins += mins;
                    prepSamples++;
                }
            }
        }

        long eligibleForCollection = completed + cancelled + rejected;
        double collectionRate = eligibleForCollection == 0 ? 100.0
                : BigDecimal.valueOf(completed * 100.0 / eligibleForCollection).setScale(1, RoundingMode.HALF_UP).doubleValue();
        double avgPrep = prepSamples == 0 ? 12.0
                : BigDecimal.valueOf(totalPrepMins / prepSamples).setScale(1, RoundingMode.HALF_UP).doubleValue();

        List<PopularItemDto> topItems = itemQtyMap.entrySet().stream()
                .map(e -> new PopularItemDto(
                        e.getKey(),
                        itemCatMap.getOrDefault(e.getKey(), "General"),
                        e.getValue()[0],
                        itemRevMap.getOrDefault(e.getKey(), BigDecimal.ZERO)
                ))
                .sorted(Comparator.comparingLong(PopularItemDto::quantitySold).reversed())
                .limit(10)
                .toList();

        List<MenuRevenueDto> revenueByMenu = menuOrderCount.entrySet().stream()
                .map(e -> new MenuRevenueDto(
                        e.getKey(),
                        menuCodeMap.getOrDefault(e.getKey(), ""),
                        e.getValue()[0],
                        menuRevMap.getOrDefault(e.getKey(), BigDecimal.ZERO)
                ))
                .sorted(Comparator.comparing(MenuRevenueDto::revenue).reversed())
                .toList();

        List<TimeSlot> todaySlots = slotRepository.findByServiceDateOrderByStartTimeAsc(today);
        List<SlotUtilizationDto> slotUtil = todaySlots.stream()
                .map(s -> new SlotUtilizationDto(
                        s.getStartTime().format(CafeClockService.TIME_FMT),
                        s.getMenu().getMenuName(),
                        s.getReservedCount(),
                        s.getCapacity(),
                        s.getCapacity() == 0 ? 0 : (int) Math.round(s.getReservedCount() * 100.0 / s.getCapacity())
                ))
                .toList();

        List<DailyTrendDto> trend = new ArrayList<>();
        for (Map.Entry<LocalDate, long[]> e : dailyCounts.entrySet()) {
            trend.add(new DailyTrendDto(
                    e.getKey().format(java.time.format.DateTimeFormatter.ofPattern("dd MMM")),
                    e.getValue()[0],
                    dailySales.getOrDefault(e.getKey(), BigDecimal.ZERO)
            ));
        }

        return new AnalyticsResponse(
                totalOrders,
                ordersToday,
                totalSales,
                salesToday,
                pending,
                active,
                completed,
                cancelled,
                rejected,
                collectionRate,
                avgPrep,
                studentRepository.count(),
                supportService.countOpenTickets(),
                topItems,
                revenueByMenu,
                slotUtil,
                trend,
                statusBreakdown
        );
    }

    @Transactional(readOnly = true)
    public String exportOrdersCsv() {
        StringBuilder sb = new StringBuilder();
        sb.append("OrderCode,Token,Date,Slot,Menu,OrderType,StudentName,USN,Status,PaymentMethod,PaymentStatus,TotalAmount,PlacedAt\n");
        for (CafeOrder o : orderRepository.findAllDetailed()) {
            String token = o.getToken() == null ? "" : o.getToken().getTokenNumber();
            String slotWindow = o.getTimeSlot().getStartTime().format(CafeClockService.TIME_FMT)
                    + "-" + o.getTimeSlot().getEndTime().format(CafeClockService.TIME_FMT);
            sb.append(csv(o.getOrderCode())).append(',')
              .append(csv(token)).append(',')
              .append(csv(o.getServiceDate().toString())).append(',')
              .append(csv(slotWindow)).append(',')
              .append(csv(o.getTimeSlot().getMenu().getMenuName())).append(',')
              .append(csv(o.getOrderType().getLabel())).append(',')
              .append(csv(o.getStudent().getUser().getFullName())).append(',')
              .append(csv(o.getStudent().getUsn())).append(',')
              .append(csv(o.getStatus().getLabel())).append(',')
              .append(csv(o.getPayment() == null ? "" : o.getPayment().getPaymentMethod().getLabel())).append(',')
              .append(csv(o.getPayment() == null ? "" : o.getPayment().getPaymentStatus().getLabel())).append(',')
              .append(o.getTotalAmount()).append(',')
              .append(csv(o.getPlacedAt().format(CafeClockService.DATE_TIME_FMT)))
              .append('\n');
        }
        return sb.toString();
    }

    private String csv(String value) {
        if (value == null) return "";
        String escaped = value.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }
}
