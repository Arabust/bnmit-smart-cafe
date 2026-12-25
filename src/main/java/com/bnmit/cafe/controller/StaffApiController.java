package com.bnmit.cafe.controller;

import com.bnmit.cafe.dto.ApiDtos.*;
import com.bnmit.cafe.model.CafeOrder;
import com.bnmit.cafe.model.Staff;
import com.bnmit.cafe.model.UserAccount;
import com.bnmit.cafe.security.CurrentUserService;
import com.bnmit.cafe.service.*;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/staff")
public class StaffApiController {

    private final CurrentUserService currentUserService;
    private final OrderService orderService;
    private final MenuService menuService;
    private final SupportService supportService;
    private final NotificationService notificationService;
    private final QrCodeService qrCodeService;

    public StaffApiController(CurrentUserService currentUserService,
                              OrderService orderService,
                              MenuService menuService,
                              SupportService supportService,
                              NotificationService notificationService,
                              QrCodeService qrCodeService) {
        this.currentUserService = currentUserService;
        this.orderService = orderService;
        this.menuService = menuService;
        this.supportService = supportService;
        this.notificationService = notificationService;
        this.qrCodeService = qrCodeService;
    }

    @GetMapping("/dashboard")
    public StaffDashboardResponse dashboard() {
        return orderService.getStaffDashboard(supportService.countOpenTickets());
    }

    @GetMapping("/orders")
    public List<OrderDto> allOrders() {
        return orderService.getAllOrders();
    }

    @GetMapping("/orders/verify")
    public List<OrderDto> verifyToken(
            @RequestParam String token,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return orderService.verifyToken(token, date);
    }

    @PostMapping("/orders/{orderId}/status")
    public OrderDto updateOrderStatus(@PathVariable Long orderId,
                                      @Valid @RequestBody OrderStatusUpdateRequest req) {
        return orderService.updateStatusByStaff(orderId, req.getStatus(), req.getReason());
    }

    @GetMapping(value = "/tokens/{orderId}/qr", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> tokenQr(@PathVariable Long orderId) {
        CafeOrder order = orderService.requireOrderEntityForQr(orderId, null);
        String payload = order.getToken() == null ? order.getOrderCode() : order.getToken().getQrPayload();
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .body(qrCodeService.generatePng(payload, 240));
    }

    @GetMapping("/items")
    public List<FoodItemDto> listItems() {
        return menuService.listFoodItems(false);
    }

    @PatchMapping("/items/{foodId}/availability")
    public FoodItemDto toggleAvailability(@PathVariable Long foodId, @RequestBody Map<String, Boolean> body) {
        boolean available = Boolean.TRUE.equals(body.get("availability"));
        return menuService.toggleAvailability(foodId, available);
    }

    @GetMapping("/tickets")
    public List<SupportTicketDto> allTickets() {
        return supportService.getAllTickets();
    }

    @PostMapping("/tickets/{ticketId}/reply")
    public SupportTicketDto replyTicket(@PathVariable Long ticketId, @Valid @RequestBody TicketMessageRequest req) {
        UserAccount sender = currentUserService.requireUserAccount();
        Staff staff = currentUserService.findStaffOrNull();
        return supportService.addMessage(ticketId, sender, staff, req.getMessage());
    }

    @PatchMapping("/tickets/{ticketId}/status")
    public SupportTicketDto updateTicketStatus(@PathVariable Long ticketId, @Valid @RequestBody TicketStatusRequest req) {
        Staff staff = currentUserService.findStaffOrNull();
        return supportService.updateStatus(ticketId, req.getStatus(), staff);
    }

    @GetMapping("/notifications")
    public Map<String, Object> notifications() {
        Long userId = currentUserService.requirePrincipal().getUserId();
        return Map.of(
                "unreadCount", notificationService.getUnreadCount(userId),
                "items", notificationService.getForUser(userId)
        );
    }

    @PostMapping("/notifications/read-all")
    public Map<String, Integer> markAllRead() {
        return Map.of("marked", notificationService.markAllRead(currentUserService.requirePrincipal().getUserId()));
    }
}
