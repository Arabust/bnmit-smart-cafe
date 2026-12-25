package com.bnmit.cafe.dto;

import com.bnmit.cafe.model.enums.*;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

public final class ApiDtos {

    private ApiDtos() {
    }

    // ---- Auth / Registration ----
    public static class StudentRegisterRequest {
        @NotBlank(message = "Full name is required")
        @Size(max = 120)
        private String fullName;

        @NotBlank(message = "College email is required")
        @Email(message = "Enter a valid email address")
        private String email;

        @NotBlank(message = "Student ID (USN) is required")
        @Size(max = 32)
        private String usn;

        @Size(max = 80)
        private String department;

        @Size(max = 20)
        private String phone;

        @NotBlank(message = "Password is required")
        @Size(min = 6, message = "Password must be at least 6 characters")
        private String password;

        public String getFullName() { return fullName; }
        public void setFullName(String fullName) { this.fullName = fullName; }
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getUsn() { return usn; }
        public void setUsn(String usn) { this.usn = usn; }
        public String getDepartment() { return department; }
        public void setDepartment(String department) { this.department = department; }
        public String getPhone() { return phone; }
        public void setPhone(String phone) { this.phone = phone; }
        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
    }

    public static class CreateStaffRequest {
        @NotBlank(message = "Full name is required")
        private String fullName;
        @NotBlank(message = "Email is required")
        @Email
        private String email;
        @NotBlank(message = "Username is required")
        private String username;
        @NotBlank(message = "Employee ID is required")
        private String employeeId;
        @NotBlank(message = "Designation is required")
        private String designation;
        private String phone;
        @NotBlank(message = "Password is required")
        @Size(min = 6)
        private String password;

        public String getFullName() { return fullName; }
        public void setFullName(String fullName) { this.fullName = fullName; }
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getUsername() { return username; }
        public void setUsername(String username) { this.username = username; }
        public String getEmployeeId() { return employeeId; }
        public void setEmployeeId(String employeeId) { this.employeeId = employeeId; }
        public String getDesignation() { return designation; }
        public void setDesignation(String designation) { this.designation = designation; }
        public String getPhone() { return phone; }
        public void setPhone(String phone) { this.phone = phone; }
        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
    }

    // ---- Menu & Food ----
    public record FoodItemDto(
            Long foodId,
            String name,
            String description,
            BigDecimal price,
            boolean availability,
            boolean discontinued,
            boolean vegetarian,
            boolean featured,
            int prepTimeMinutes,
            String imageUrl,
            Long categoryId,
            String categoryName,
            String cuisineGroup,
            List<String> menuCodes
    ) {}

    public record MenuDto(
            Long menuId,
            String menuCode,
            String menuName,
            String subtitle,
            String tokenPrefix,
            String startTime,
            String endTime,
            String startTimeDisplay,
            String endTimeDisplay,
            boolean alwaysAvailable,
            String activeDays,
            boolean preOrderAllowed,
            boolean enabled,
            int displayOrder,
            String liveStatus, // ALWAYS_AVAILABLE, ACTIVE, UPCOMING, CLOSED, DISABLED
            String liveStatusLabel,
            boolean immediateOrderEligible,
            List<FoodItemDto> items
    ) {}

    public record CategoryDto(Long categoryId, String categoryName, String cuisineGroup, int displayOrder) {}

    public record MenusOverviewResponse(
            String serverTimeIst,
            String serverDateDisplay,
            String serverTimeDisplay,
            String timezone,
            String openingTime,
            String closingTime,
            boolean cafeOpenNow,
            List<MenuDto> menus,
            List<CategoryDto> categories
    ) {}

    public static class FoodItemRequest {
        @NotBlank(message = "Item name is required")
        private String name;
        private String description;
        @NotNull(message = "Price is required")
        @DecimalMin(value = "1.00", message = "Price must be at least 1.00")
        private BigDecimal price;
        private boolean availability = true;
        private boolean vegetarian = true;
        private boolean featured = false;
        @Min(1)
        @Max(120)
        private int prepTimeMinutes = 10;
        private String imageUrl;
        @NotNull(message = "Category is required")
        private Long categoryId;
        private List<Long> menuIds;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public BigDecimal getPrice() { return price; }
        public void setPrice(BigDecimal price) { this.price = price; }
        public boolean isAvailability() { return availability; }
        public void setAvailability(boolean availability) { this.availability = availability; }
        public boolean isVegetarian() { return vegetarian; }
        public void setVegetarian(boolean vegetarian) { this.vegetarian = vegetarian; }
        public boolean isFeatured() { return featured; }
        public void setFeatured(boolean featured) { this.featured = featured; }
        public int getPrepTimeMinutes() { return prepTimeMinutes; }
        public void setPrepTimeMinutes(int prepTimeMinutes) { this.prepTimeMinutes = prepTimeMinutes; }
        public String getImageUrl() { return imageUrl; }
        public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
        public Long getCategoryId() { return categoryId; }
        public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
        public List<Long> getMenuIds() { return menuIds; }
        public void setMenuIds(List<Long> menuIds) { this.menuIds = menuIds; }
    }

    public static class MenuUpdateRequest {
        private String menuCode;
        @NotBlank(message = "Menu name is required")
        private String menuName;
        private String subtitle;
        @NotBlank(message = "Token prefix is required")
        private String tokenPrefix;
        @NotNull(message = "Start time is required")
        private LocalTime startTime;
        @NotNull(message = "End time is required")
        private LocalTime endTime;
        private boolean alwaysAvailable;
        private String activeDays = "MON,TUE,WED,THU,FRI,SAT,SUN";
        private boolean preOrderAllowed = true;
        private boolean enabled = true;
        private int displayOrder = 0;

        public String getMenuCode() { return menuCode; }
        public void setMenuCode(String menuCode) { this.menuCode = menuCode; }
        public String getMenuName() { return menuName; }
        public void setMenuName(String menuName) { this.menuName = menuName; }
        public String getSubtitle() { return subtitle; }
        public void setSubtitle(String subtitle) { this.subtitle = subtitle; }
        public String getTokenPrefix() { return tokenPrefix; }
        public void setTokenPrefix(String tokenPrefix) { this.tokenPrefix = tokenPrefix; }
        public LocalTime getStartTime() { return startTime; }
        public void setStartTime(LocalTime startTime) { this.startTime = startTime; }
        public LocalTime getEndTime() { return endTime; }
        public void setEndTime(LocalTime endTime) { this.endTime = endTime; }
        public boolean isAlwaysAvailable() { return alwaysAvailable; }
        public void setAlwaysAvailable(boolean alwaysAvailable) { this.alwaysAvailable = alwaysAvailable; }
        public String getActiveDays() { return activeDays; }
        public void setActiveDays(String activeDays) { this.activeDays = activeDays; }
        public boolean isPreOrderAllowed() { return preOrderAllowed; }
        public void setPreOrderAllowed(boolean preOrderAllowed) { this.preOrderAllowed = preOrderAllowed; }
        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public int getDisplayOrder() { return displayOrder; }
        public void setDisplayOrder(int displayOrder) { this.displayOrder = displayOrder; }
    }

    // ---- Slots ----
    public record TimeSlotDto(
            Long slotId,
            Long menuId,
            String menuCode,
            String menuName,
            LocalDate serviceDate,
            String serviceDateDisplay,
            String startTime,
            String endTime,
            String windowDisplay,
            int capacity,
            int reservedCount,
            int remainingCapacity,
            String tokenPrefix,
            String orderDeadlineDisplay,
            boolean deadlinePassed,
            boolean full,
            boolean active,
            boolean eligibleNow,
            boolean isImmediateWindow,
            String statusLabel
    ) {}

    public static class SlotRequest {
        @NotNull
        private Long menuId;
        @NotNull
        private LocalDate serviceDate;
        @NotNull
        private LocalTime startTime;
        @NotNull
        private LocalTime endTime;
        @Min(1)
        @Max(500)
        private int capacity = 25;
        private LocalDateTime orderDeadline;
        private boolean active = true;

        public Long getMenuId() { return menuId; }
        public void setMenuId(Long menuId) { this.menuId = menuId; }
        public LocalDate getServiceDate() { return serviceDate; }
        public void setServiceDate(LocalDate serviceDate) { this.serviceDate = serviceDate; }
        public LocalTime getStartTime() { return startTime; }
        public void setStartTime(LocalTime startTime) { this.startTime = startTime; }
        public LocalTime getEndTime() { return endTime; }
        public void setEndTime(LocalTime endTime) { this.endTime = endTime; }
        public int getCapacity() { return capacity; }
        public void setCapacity(int capacity) { this.capacity = capacity; }
        public LocalDateTime getOrderDeadline() { return orderDeadline; }
        public void setOrderDeadline(LocalDateTime orderDeadline) { this.orderDeadline = orderDeadline; }
        public boolean isActive() { return active; }
        public void setActive(boolean active) { this.active = active; }
    }

    // ---- Cart ----
    public static class CartItemRequest {
        @NotNull
        private Long foodId;
        @Min(1)
        @Max(30)
        private int quantity = 1;

        public Long getFoodId() { return foodId; }
        public void setFoodId(Long foodId) { this.foodId = foodId; }
        public int getQuantity() { return quantity; }
        public void setQuantity(int quantity) { this.quantity = quantity; }
    }

    public record CartItemDto(
            Long foodId,
            String name,
            BigDecimal unitPrice,
            int quantity,
            BigDecimal lineTotal,
            boolean available,
            String categoryName,
            String imageUrl,
            List<String> menuCodes
    ) {}

    public record CartDto(
            List<CartItemDto> items,
            int totalQuantity,
            BigDecimal totalAmount,
            String requiredMenuCode,
            String requiredMenuHint,
            boolean hasMixedTimedMenus
    ) {}

    // ---- Orders ----
    public static class PlaceOrderRequest {
        @NotNull(message = "Please select a pickup time slot")
        private Long slotId;
        private PaymentMethod paymentMethod = PaymentMethod.PAY_AT_COUNTER;
        @Size(max = 400)
        private String specialInstructions;

        public Long getSlotId() { return slotId; }
        public void setSlotId(Long slotId) { this.slotId = slotId; }
        public PaymentMethod getPaymentMethod() { return paymentMethod; }
        public void setPaymentMethod(PaymentMethod paymentMethod) { this.paymentMethod = paymentMethod; }
        public String getSpecialInstructions() { return specialInstructions; }
        public void setSpecialInstructions(String specialInstructions) { this.specialInstructions = specialInstructions; }
    }

    public static class OrderStatusUpdateRequest {
        @NotNull
        private OrderStatus status;
        @Size(max = 255)
        private String reason;

        public OrderStatus getStatus() { return status; }
        public void setStatus(OrderStatus status) { this.status = status; }
        public String getReason() { return reason; }
        public void setReason(String reason) { this.reason = reason; }
    }

    public record OrderItemDto(
            Long foodId,
            String name,
            BigDecimal unitPrice,
            int quantity,
            BigDecimal lineTotal
    ) {}

    public record OrderDto(
            Long orderId,
            String orderCode,
            String tokenNumber,
            String qrPayload,
            Long studentId,
            String studentName,
            String studentUsn,
            Long slotId,
            String menuCode,
            String menuName,
            LocalDate serviceDate,
            String serviceDateDisplay,
            String slotWindowDisplay,
            String orderType,
            BigDecimal totalAmount,
            OrderStatus status,
            String statusLabel,
            PaymentMethod paymentMethod,
            String paymentMethodLabel,
            PaymentStatus paymentStatus,
            String paymentRef,
            String specialInstructions,
            String rejectionReason,
            String cancellationReason,
            String placedAtDisplay,
            String updatedAtDisplay,
            String readyAtDisplay,
            String collectedAtDisplay,
            boolean cancellable,
            List<OrderItemDto> items
    ) {}

    // ---- Support ----
    public static class CreateTicketRequest {
        private Long orderId;
        @NotNull
        private TicketCategory category;
        @NotBlank
        @Size(max = 160)
        private String subject;
        @NotBlank
        @Size(max = 1000)
        private String description;

        public Long getOrderId() { return orderId; }
        public void setOrderId(Long orderId) { this.orderId = orderId; }
        public TicketCategory getCategory() { return category; }
        public void setCategory(TicketCategory category) { this.category = category; }
        public String getSubject() { return subject; }
        public void setSubject(String subject) { this.subject = subject; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
    }

    public static class TicketMessageRequest {
        @NotBlank
        @Size(max = 1000)
        private String message;

        public String getMessage() { return message; }
        public void setMessage(String message) { this.message = message; }
    }

    public static class TicketStatusRequest {
        @NotNull
        private TicketStatus status;

        public TicketStatus getStatus() { return status; }
        public void setStatus(TicketStatus status) { this.status = status; }
    }

    public record SupportMessageDto(
            Long messageId,
            String senderName,
            Role senderRole,
            String message,
            String createdAtDisplay
    ) {}

    public record SupportTicketDto(
            Long ticketId,
            String ticketCode,
            Long studentId,
            String studentName,
            String studentUsn,
            Long orderId,
            String orderCode,
            String tokenNumber,
            TicketCategory category,
            String categoryLabel,
            String subject,
            String description,
            TicketStatus status,
            String statusLabel,
            String assignedStaffName,
            String createdAtDisplay,
            String updatedAtDisplay,
            List<SupportMessageDto> messages
    ) {}

    // ---- Notifications ----
    public record NotificationDto(
            Long notificationId,
            String title,
            String message,
            NotificationType type,
            Long relatedOrderId,
            boolean read,
            String createdAtDisplay
    ) {}

    // ---- Staff Dashboard & Admin Analytics ----
    public record StaffDashboardResponse(
            String serverTimeDisplay,
            long totalOrdersToday,
            long pendingCount,
            long acceptedCount,
            long preparingCount,
            long readyCount,
            long collectedCount,
            long upcomingPreOrdersCount,
            long openTicketsCount,
            List<OrderDto> currentOrders,
            List<OrderDto> upcomingPreOrders,
            List<OrderDto> recentHistory
    ) {}

    public record PopularItemDto(String itemName, String categoryName, long quantitySold, BigDecimal revenue) {}
    public record MenuRevenueDto(String menuName, String menuCode, long ordersCount, BigDecimal revenue) {}
    public record SlotUtilizationDto(String label, String menuName, int reserved, int capacity, int percent) {}
    public record DailyTrendDto(String dateLabel, long ordersCount, BigDecimal revenue) {}

    public record AnalyticsResponse(
            long totalOrders,
            long ordersToday,
            BigDecimal totalSales,
            BigDecimal salesToday,
            long pendingOrders,
            long activeOrders,
            long completedOrders,
            long cancelledOrders,
            long rejectedOrders,
            double collectionRatePercent,
            double averagePrepMinutes,
            long activeStudents,
            long openTickets,
            List<PopularItemDto> topItems,
            List<MenuRevenueDto> revenueByMenu,
            List<SlotUtilizationDto> slotUtilization,
            List<DailyTrendDto> dailyTrend,
            Map<String, Long> statusBreakdown
    ) {}

    public record UserSummaryDto(
            Long userId,
            String fullName,
            String email,
            String username,
            Role role,
            String identifier,
            String detail,
            boolean enabled,
            boolean emailVerified,
            String createdAtDisplay
    ) {}
}
