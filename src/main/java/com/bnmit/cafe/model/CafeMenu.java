package com.bnmit.cafe.model;

import jakarta.persistence.*;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "menus")
public class CafeMenu {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "menu_id")
    private Long menuId;

    @Column(name = "menu_code", nullable = false, unique = true, length = 30)
    private String menuCode;

    @Column(name = "menu_name", nullable = false, length = 100)
    private String menuName;

    @Column(length = 180)
    private String subtitle;

    @Column(name = "token_prefix", nullable = false, length = 5)
    private String tokenPrefix;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Column(name = "always_available", nullable = false)
    private boolean alwaysAvailable = false;

    @Column(name = "active_days", nullable = false, length = 60)
    private String activeDays = "MON,TUE,WED,THU,FRI,SAT,SUN";

    @Column(name = "pre_order_allowed", nullable = false)
    private boolean preOrderAllowed = true;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "display_order", nullable = false)
    private int displayOrder = 0;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "menu_items",
            joinColumns = @JoinColumn(name = "menu_id"),
            inverseJoinColumns = @JoinColumn(name = "food_id")
    )
    private Set<FoodItem> items = new HashSet<>();

    public CafeMenu() {
    }

    public CafeMenu(String menuCode, String menuName, String subtitle, String tokenPrefix,
                    LocalTime startTime, LocalTime endTime, boolean alwaysAvailable, int displayOrder) {
        this.menuCode = menuCode.toUpperCase();
        this.menuName = menuName;
        this.subtitle = subtitle;
        this.tokenPrefix = tokenPrefix.toUpperCase();
        this.startTime = startTime;
        this.endTime = endTime;
        this.alwaysAvailable = alwaysAvailable;
        this.displayOrder = displayOrder;
    }

    public boolean isActiveOnDay(DayOfWeek dayOfWeek) {
        if (alwaysAvailable) {
            return true;
        }
        String shortDay = dayOfWeek.name().substring(0, 3);
        return Arrays.stream(activeDays.split(","))
                .map(String::trim)
                .anyMatch(d -> d.equalsIgnoreCase(shortDay));
    }

    public boolean isActiveAt(LocalTime time, DayOfWeek day) {
        if (!enabled) {
            return false;
        }
        if (alwaysAvailable) {
            return true;
        }
        if (!isActiveOnDay(day)) {
            return false;
        }
        return !time.isBefore(startTime) && time.isBefore(endTime);
    }

    public Long getMenuId() {
        return menuId;
    }

    public void setMenuId(Long menuId) {
        this.menuId = menuId;
    }

    public String getMenuCode() {
        return menuCode;
    }

    public void setMenuCode(String menuCode) {
        this.menuCode = menuCode == null ? null : menuCode.toUpperCase();
    }

    public String getMenuName() {
        return menuName;
    }

    public void setMenuName(String menuName) {
        this.menuName = menuName;
    }

    public String getSubtitle() {
        return subtitle;
    }

    public void setSubtitle(String subtitle) {
        this.subtitle = subtitle;
    }

    public String getTokenPrefix() {
        return tokenPrefix;
    }

    public void setTokenPrefix(String tokenPrefix) {
        this.tokenPrefix = tokenPrefix == null ? null : tokenPrefix.toUpperCase();
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalTime startTime) {
        this.startTime = startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public void setEndTime(LocalTime endTime) {
        this.endTime = endTime;
    }

    public boolean isAlwaysAvailable() {
        return alwaysAvailable;
    }

    public void setAlwaysAvailable(boolean alwaysAvailable) {
        this.alwaysAvailable = alwaysAvailable;
    }

    public String getActiveDays() {
        return activeDays;
    }

    public void setActiveDays(String activeDays) {
        this.activeDays = activeDays;
    }

    public boolean isPreOrderAllowed() {
        return preOrderAllowed;
    }

    public void setPreOrderAllowed(boolean preOrderAllowed) {
        this.preOrderAllowed = preOrderAllowed;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public int getDisplayOrder() {
        return displayOrder;
    }

    public void setDisplayOrder(int displayOrder) {
        this.displayOrder = displayOrder;
    }

    public Set<FoodItem> getItems() {
        return items;
    }

    public void setItems(Set<FoodItem> items) {
        this.items = items;
    }
}
