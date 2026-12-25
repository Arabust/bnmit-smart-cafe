package com.bnmit.cafe.controller;

import com.bnmit.cafe.dto.ApiDtos.*;
import com.bnmit.cafe.security.CurrentUserService;
import com.bnmit.cafe.service.*;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminApiController {

    private final AnalyticsService analyticsService;
    private final MenuService menuService;
    private final SlotService slotService;
    private final AuthService authService;
    private final OrderService orderService;
    private final SupportService supportService;
    private final CafeSettingsService settingsService;
    private final CafeClockService clockService;
    private final CurrentUserService currentUserService;

    public AdminApiController(AnalyticsService analyticsService,
                              MenuService menuService,
                              SlotService slotService,
                              AuthService authService,
                              OrderService orderService,
                              SupportService supportService,
                              CafeSettingsService settingsService,
                              CafeClockService clockService,
                              CurrentUserService currentUserService) {
        this.analyticsService = analyticsService;
        this.menuService = menuService;
        this.slotService = slotService;
        this.authService = authService;
        this.orderService = orderService;
        this.supportService = supportService;
        this.settingsService = settingsService;
        this.clockService = clockService;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/analytics")
    public AnalyticsResponse analytics(@RequestParam(defaultValue = "7") int days) {
        return analyticsService.getAnalytics(days);
    }

    @GetMapping("/orders")
    public List<OrderDto> allOrders() {
        return orderService.getAllOrders();
    }

    @GetMapping(value = "/orders/export", produces = "text/csv")
    public ResponseEntity<byte[]> exportOrdersCsv() {
        String csv = analyticsService.exportOrdersCsv();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"bnmit-cafe-orders.csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }

    // ---- Menus ----
    @GetMapping("/menus")
    public MenusOverviewResponse menus() {
        return menuService.getMenusOverview(true);
    }

    @PostMapping("/menus")
    public ResponseEntity<MenuDto> createMenu(@Valid @RequestBody MenuUpdateRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(menuService.createMenu(req));
    }

    @PutMapping("/menus/{menuId}")
    public MenuDto updateMenu(@PathVariable Long menuId, @Valid @RequestBody MenuUpdateRequest req) {
        return menuService.updateMenu(menuId, req);
    }

    // ---- Categories ----
    @GetMapping("/categories")
    public List<CategoryDto> categories() {
        return menuService.listCategories();
    }

    @PostMapping("/categories")
    public ResponseEntity<CategoryDto> createCategory(@RequestBody Map<String, String> body) {
        int order = 10;
        try {
            if (body.get("displayOrder") != null) {
                order = Integer.parseInt(body.get("displayOrder"));
            }
        } catch (NumberFormatException ignored) {
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(
                menuService.createCategory(body.get("categoryName"), body.get("cuisineGroup"), order));
    }

    // ---- Food Items ----
    @GetMapping("/items")
    public List<FoodItemDto> listItems() {
        return menuService.listFoodItems(false);
    }

    @PostMapping("/items")
    public ResponseEntity<FoodItemDto> createItem(@Valid @RequestBody FoodItemRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(menuService.createFoodItem(req));
    }

    @PutMapping("/items/{foodId}")
    public FoodItemDto updateItem(@PathVariable Long foodId, @Valid @RequestBody FoodItemRequest req) {
        return menuService.updateFoodItem(foodId, req);
    }

    @DeleteMapping("/items/{foodId}")
    public Map<String, String> removeItem(@PathVariable Long foodId) {
        menuService.discontinueFoodItem(foodId);
        return Map.of("message", "Item marked discontinued and removed from active menus.");
    }

    // ---- Pickup Slots ----
    @GetMapping("/slots")
    public List<TimeSlotDto> listSlots(@RequestParam(defaultValue = "2") int daysAhead) {
        return slotService.getAllUpcomingSlots(daysAhead);
    }

    @PostMapping("/slots")
    public ResponseEntity<TimeSlotDto> createSlot(@Valid @RequestBody SlotRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(slotService.createSlot(req));
    }

    @PutMapping("/slots/{slotId}")
    public TimeSlotDto updateSlot(@PathVariable Long slotId, @RequestBody Map<String, Object> body) {
        int capacity = Integer.parseInt(String.valueOf(body.getOrDefault("capacity", "20")));
        boolean active = Boolean.parseBoolean(String.valueOf(body.getOrDefault("active", "true")));
        LocalDateTime deadline = null;
        Object rawDeadline = body.get("orderDeadline");
        if (rawDeadline != null && !String.valueOf(rawDeadline).isBlank()) {
            deadline = LocalDateTime.parse(String.valueOf(rawDeadline));
        }
        return slotService.updateSlot(slotId, capacity, active, deadline);
    }

    @PostMapping("/slots/generate")
    public Map<String, Object> generateSlots(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(defaultValue = "3") int days) {
        LocalDate start = startDate == null ? clockService.today() : startDate;
        int created = slotService.generateSlotsForRange(start, Math.max(1, Math.min(days, 14)));
        return Map.of("created", created, "startDate", start.toString(), "days", days);
    }

    // ---- Users & Staff ----
    @GetMapping("/users")
    public List<UserSummaryDto> users() {
        return authService.listAllUsers();
    }

    @PostMapping("/staff")
    public ResponseEntity<UserSummaryDto> createStaff(@Valid @RequestBody CreateStaffRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.createStaffAccount(req));
    }

    @PatchMapping("/users/{userId}/status")
    public UserSummaryDto toggleUserStatus(@PathVariable Long userId, @RequestBody Map<String, Boolean> body) {
        return authService.toggleUserEnabled(userId, Boolean.TRUE.equals(body.get("enabled")));
    }

    // ---- Support ----
    @GetMapping("/tickets")
    public List<SupportTicketDto> allTickets() {
        return supportService.getAllTickets();
    }

    @PostMapping("/tickets/{ticketId}/reply")
    public SupportTicketDto replyTicket(@PathVariable Long ticketId, @Valid @RequestBody TicketMessageRequest req) {
        return supportService.addMessage(ticketId, currentUserService.requireUserAccount(), null, req.getMessage());
    }

    @PatchMapping("/tickets/{ticketId}/status")
    public SupportTicketDto updateTicketStatus(@PathVariable Long ticketId, @Valid @RequestBody TicketStatusRequest req) {
        return supportService.updateStatus(ticketId, req.getStatus(), null);
    }

    // ---- Settings ----
    @GetMapping("/settings")
    public Map<String, String> settings() {
        return settingsService.getAllAsMap();
    }

    @PutMapping("/settings")
    public Map<String, String> updateSettings(@RequestBody Map<String, String> body) {
        return settingsService.updateSettings(body);
    }
}
