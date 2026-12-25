package com.bnmit.cafe;

import com.bnmit.cafe.dto.ApiDtos.MenuDto;
import com.bnmit.cafe.dto.ApiDtos.MenusOverviewResponse;
import com.bnmit.cafe.dto.ApiDtos.OrderDto;
import com.bnmit.cafe.exception.BusinessRuleException;
import com.bnmit.cafe.exception.SlotUnavailableException;
import com.bnmit.cafe.exception.UnauthorizedAccessException;
import com.bnmit.cafe.model.*;
import com.bnmit.cafe.model.enums.OrderStatus;
import com.bnmit.cafe.model.enums.PaymentMethod;
import com.bnmit.cafe.repository.*;
import com.bnmit.cafe.service.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class SmartCafeBusinessAndConcurrencyTest {

    @Autowired private CafeClockService clockService;
    @Autowired private MenuService menuService;
    @Autowired private OrderService orderService;
    @Autowired private CafeMenuRepository menuRepo;
    @Autowired private FoodItemRepository foodRepo;
    @Autowired private StudentRepository studentRepo;
    @Autowired private TimeSlotRepository slotRepo;

    @AfterEach
    void resetClock() {
        clockService.resetClock();
    }

    @Test
    void customMenusMatchSpecificationAndEvaluateDynamicallyInIst() {
        LocalDate testDay = LocalDate.of(2026, 12, 28); // Monday

        // 09:00 AM IST -> Morning Active, Lunch Upcoming, Snacks Always Available
        clockService.setFixedClock(Clock.fixed(
                LocalDateTime.of(testDay, LocalTime.of(9, 0)).atZone(ZoneId.of("Asia/Kolkata")).toInstant(),
                ZoneId.of("Asia/Kolkata")));
        MenusOverviewResponse morningView = menuService.getMenusOverview(false);
        assertEquals("ACTIVE", findMenu(morningView, "MORNING").liveStatus());
        assertEquals("UPCOMING", findMenu(morningView, "LUNCH").liveStatus());
        assertEquals("ALWAYS_AVAILABLE", findMenu(morningView, "SNACKS").liveStatus());
        assertTrue(findMenu(morningView, "MORNING").subtitle().contains("South Indian"));
        assertTrue(findMenu(morningView, "LUNCH").subtitle().contains("Chinese"));
        assertTrue(findMenu(morningView, "LUNCH").subtitle().contains("North Indian"));
        assertTrue(findMenu(morningView, "LUNCH").subtitle().contains("Simple South Indian"));

        // 01:00 PM IST -> Morning Closed, Lunch Active, Snacks Always Available
        clockService.setFixedClock(Clock.fixed(
                LocalDateTime.of(testDay, LocalTime.of(13, 0)).atZone(ZoneId.of("Asia/Kolkata")).toInstant(),
                ZoneId.of("Asia/Kolkata")));
        MenusOverviewResponse lunchView = menuService.getMenusOverview(false);
        assertEquals("CLOSED", findMenu(lunchView, "MORNING").liveStatus());
        assertEquals("ACTIVE", findMenu(lunchView, "LUNCH").liveStatus());
        assertEquals("ALWAYS_AVAILABLE", findMenu(lunchView, "SNACKS").liveStatus());

        // 04:00 PM IST -> Morning & Lunch Closed, Snacks STILL Always Available
        clockService.setFixedClock(Clock.fixed(
                LocalDateTime.of(testDay, LocalTime.of(16, 0)).atZone(ZoneId.of("Asia/Kolkata")).toInstant(),
                ZoneId.of("Asia/Kolkata")));
        MenusOverviewResponse eveningView = menuService.getMenusOverview(false);
        assertEquals("CLOSED", findMenu(eveningView, "MORNING").liveStatus());
        assertEquals("CLOSED", findMenu(eveningView, "LUNCH").liveStatus());
        assertEquals("ALWAYS_AVAILABLE", findMenu(eveningView, "SNACKS").liveStatus());
    }

    @Test
    void concurrentOrdersRespectCapacityAndNeverDuplicateOrReuseTokens() throws Exception {
        LocalDate futureDate = clockService.today().plusDays(10);
        CafeMenu lunchMenu = menuRepo.findByMenuCodeIgnoreCase("LUNCH").orElseThrow();
        TimeSlot tightSlot = slotRepo.save(new TimeSlot(
                lunchMenu,
                futureDate,
                LocalTime.of(13, 0),
                LocalTime.of(13, 30),
                5,
                LocalDateTime.of(futureDate, LocalTime.of(12, 50))
        ));
        Student student = studentRepo.findByUsnIgnoreCase("1BG23CS015").orElseThrow();
        FoodItem friedRice = foodRepo.findByNameIgnoreCase("Veg Fried Rice").orElseThrow();

        int threads = 12;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        Set<String> tokens = ConcurrentHashMap.newKeySet();
        List<Long> createdIds = Collections.synchronizedList(new ArrayList<>());
        AtomicInteger failures = new AtomicInteger();

        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    OrderDto dto = orderService.placeOrderInternal(
                            student, tightSlot.getSlotId(), Map.of(friedRice.getFoodId(), 1),
                            PaymentMethod.PAY_AT_COUNTER, "Concurrency test");
                    tokens.add(dto.tokenNumber());
                    createdIds.add(dto.orderId());
                } catch (SlotUnavailableException ex) {
                    failures.incrementAndGet();
                } catch (Exception ex) {
                    throw new RuntimeException(ex);
                }
            }));
        }

        ready.await(5, TimeUnit.SECONDS);
        start.countDown();
        for (Future<?> f : futures) {
            f.get(15, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertEquals(5, tokens.size(), "Exactly 5 orders should succeed and have unique tokens");
        assertEquals(7, failures.get(), "Remaining 7 concurrent requests must be rejected as slot full");

        TimeSlot afterBurst = slotRepo.findById(tightSlot.getSlotId()).orElseThrow();
        assertEquals(5, afterBurst.getReservedCount());
        assertEquals(5, afterBurst.getNextTokenSeq());

        // Cancel one order -> releases capacity (reserved = 4), but next token MUST be L006 (no reuse!)
        orderService.cancelByStudent(createdIds.get(0), student, "Test cancel");
        TimeSlot afterCancel = slotRepo.findById(tightSlot.getSlotId()).orElseThrow();
        assertEquals(4, afterCancel.getReservedCount());

        OrderDto sixthOrder = orderService.placeOrderInternal(
                student, tightSlot.getSlotId(), Map.of(friedRice.getFoodId(), 1),
                PaymentMethod.UPI_SIMULATED, "After cancel");
        assertEquals("L006", sixthOrder.tokenNumber(), "Cancelled tokens must never be reused");
    }

    @Test
    void snacksAllowedInAnySlotButTimedMenuItemRejectedInWrongSlot() {
        LocalDate futureDate = clockService.today().plusDays(11);
        CafeMenu lunchMenu = menuRepo.findByMenuCodeIgnoreCase("LUNCH").orElseThrow();
        TimeSlot lunchSlot = slotRepo.save(new TimeSlot(
                lunchMenu,
                futureDate,
                LocalTime.of(12, 30),
                LocalTime.of(13, 0),
                20,
                LocalDateTime.of(futureDate, LocalTime.of(12, 20))
        ));

        Student student = studentRepo.findByUsnIgnoreCase("1BG23EC042").orElseThrow();
        FoodItem samosa = foodRepo.findByNameIgnoreCase("Samosa (2 pcs)").orElseThrow();
        FoodItem masalaDosa = foodRepo.findByNameIgnoreCase("Masala Dosa").orElseThrow();

        // Always-Available snack succeeds inside Lunch slot
        OrderDto snackInLunch = orderService.placeOrderInternal(
                student, lunchSlot.getSlotId(), Map.of(samosa.getFoodId(), 2),
                PaymentMethod.PAY_AT_COUNTER, "");
        assertEquals(0, samosa.getPrice().multiply(java.math.BigDecimal.valueOf(2)).compareTo(snackInLunch.totalAmount()));

        // Morning South Indian Masala Dosa rejected in Lunch slot
        assertThrows(BusinessRuleException.class, () -> orderService.placeOrderInternal(
                student, lunchSlot.getSlotId(), Map.of(masalaDosa.getFoodId(), 1),
                PaymentMethod.PAY_AT_COUNTER, ""));

        // Student isolation (BR-05)
        Student otherStudent = studentRepo.findByUsnIgnoreCase("1BG23CS015").orElseThrow();
        assertThrows(UnauthorizedAccessException.class, () ->
                orderService.getOrderForStudent(snackInLunch.orderId(), otherStudent));

        // Cancelled order cannot be prepared (BR-09)
        orderService.cancelByStudent(snackInLunch.orderId(), student, "Changed mind");
        assertThrows(BusinessRuleException.class, () ->
                orderService.updateStatusByStaff(snackInLunch.orderId(), OrderStatus.PREPARING, ""));
    }

    private MenuDto findMenu(MenusOverviewResponse resp, String code) {
        return resp.menus().stream()
                .filter(m -> m.menuCode().equalsIgnoreCase(code))
                .findFirst()
                .orElseThrow();
    }
}
