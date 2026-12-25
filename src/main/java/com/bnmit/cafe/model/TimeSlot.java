package com.bnmit.cafe.model;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(name = "time_slots", uniqueConstraints = {
        @UniqueConstraint(name = "uk_slot_menu_date_start", columnNames = {"menu_id", "service_date", "start_time"})
})
public class TimeSlot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "slot_id")
    private Long slotId;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "menu_id", nullable = false)
    private CafeMenu menu;

    @Column(name = "service_date", nullable = false)
    private LocalDate serviceDate;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Column(nullable = false)
    private int capacity;

    @Column(name = "reserved_count", nullable = false)
    private int reservedCount = 0;

    @Column(name = "next_token_seq", nullable = false)
    private int nextTokenSeq = 0;

    @Column(name = "token_prefix", nullable = false, length = 5)
    private String tokenPrefix;

    @Column(name = "order_deadline", nullable = false)
    private LocalDateTime orderDeadline;

    @Column(nullable = false)
    private boolean active = true;

    public TimeSlot() {
    }

    public TimeSlot(CafeMenu menu, LocalDate serviceDate, LocalTime startTime, LocalTime endTime,
                    int capacity, LocalDateTime orderDeadline) {
        this.menu = menu;
        this.serviceDate = serviceDate;
        this.startTime = startTime;
        this.endTime = endTime;
        this.capacity = capacity;
        this.tokenPrefix = menu.getTokenPrefix();
        this.orderDeadline = orderDeadline;
        this.reservedCount = 0;
        this.nextTokenSeq = 0;
        this.active = true;
    }

    public int getRemainingCapacity() {
        return Math.max(0, capacity - reservedCount);
    }

    public boolean isFull() {
        return reservedCount >= capacity;
    }

    public Long getSlotId() {
        return slotId;
    }

    public void setSlotId(Long slotId) {
        this.slotId = slotId;
    }

    public CafeMenu getMenu() {
        return menu;
    }

    public void setMenu(CafeMenu menu) {
        this.menu = menu;
    }

    public LocalDate getServiceDate() {
        return serviceDate;
    }

    public void setServiceDate(LocalDate serviceDate) {
        this.serviceDate = serviceDate;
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

    public int getCapacity() {
        return capacity;
    }

    public void setCapacity(int capacity) {
        this.capacity = capacity;
    }

    public int getReservedCount() {
        return reservedCount;
    }

    public void setReservedCount(int reservedCount) {
        this.reservedCount = reservedCount;
    }

    public int getNextTokenSeq() {
        return nextTokenSeq;
    }

    public void setNextTokenSeq(int nextTokenSeq) {
        this.nextTokenSeq = nextTokenSeq;
    }

    public String getTokenPrefix() {
        return tokenPrefix;
    }

    public void setTokenPrefix(String tokenPrefix) {
        this.tokenPrefix = tokenPrefix;
    }

    public LocalDateTime getOrderDeadline() {
        return orderDeadline;
    }

    public void setOrderDeadline(LocalDateTime orderDeadline) {
        this.orderDeadline = orderDeadline;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
