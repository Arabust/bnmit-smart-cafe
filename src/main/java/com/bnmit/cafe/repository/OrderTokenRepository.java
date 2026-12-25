package com.bnmit.cafe.repository;

import com.bnmit.cafe.model.OrderToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface OrderTokenRepository extends JpaRepository<OrderToken, Long> {
    Optional<OrderToken> findByOrderOrderId(Long orderId);
    Optional<OrderToken> findByTimeSlotSlotIdAndTokenNumberIgnoreCase(Long slotId, String tokenNumber);
    List<OrderToken> findByServiceDateAndTokenNumberIgnoreCase(LocalDate serviceDate, String tokenNumber);
    boolean existsByTimeSlotSlotIdAndTokenNumber(Long slotId, String tokenNumber);
}
