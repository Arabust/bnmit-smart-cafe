package com.bnmit.cafe.model;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "tokens", uniqueConstraints = {
        @UniqueConstraint(name = "uk_token_slot_number", columnNames = {"slot_id", "token_number"})
})
public class OrderToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "token_id")
    private Long tokenId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, unique = true)
    private CafeOrder order;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "slot_id", nullable = false)
    private TimeSlot timeSlot;

    @Column(name = "service_date", nullable = false)
    private LocalDate serviceDate;

    @Column(name = "token_number", nullable = false, length = 20)
    private String tokenNumber;

    @Column(name = "qr_payload", nullable = false, length = 200)
    private String qrPayload;

    @Column(name = "generated_at", nullable = false)
    private LocalDateTime generatedAt;

    public OrderToken() {
    }

    public OrderToken(CafeOrder order, TimeSlot timeSlot, String tokenNumber, String qrPayload, LocalDateTime generatedAt) {
        this.order = order;
        this.timeSlot = timeSlot;
        this.serviceDate = timeSlot.getServiceDate();
        this.tokenNumber = tokenNumber;
        this.qrPayload = qrPayload;
        this.generatedAt = generatedAt;
    }

    public Long getTokenId() {
        return tokenId;
    }

    public void setTokenId(Long tokenId) {
        this.tokenId = tokenId;
    }

    public CafeOrder getOrder() {
        return order;
    }

    public void setOrder(CafeOrder order) {
        this.order = order;
    }

    public TimeSlot getTimeSlot() {
        return timeSlot;
    }

    public void setTimeSlot(TimeSlot timeSlot) {
        this.timeSlot = timeSlot;
    }

    public LocalDate getServiceDate() {
        return serviceDate;
    }

    public void setServiceDate(LocalDate serviceDate) {
        this.serviceDate = serviceDate;
    }

    public String getTokenNumber() {
        return tokenNumber;
    }

    public void setTokenNumber(String tokenNumber) {
        this.tokenNumber = tokenNumber;
    }

    public String getQrPayload() {
        return qrPayload;
    }

    public void setQrPayload(String qrPayload) {
        this.qrPayload = qrPayload;
    }

    public LocalDateTime getGeneratedAt() {
        return generatedAt;
    }

    public void setGeneratedAt(LocalDateTime generatedAt) {
        this.generatedAt = generatedAt;
    }
}
