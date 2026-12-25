package com.bnmit.cafe.repository;

import com.bnmit.cafe.model.CafeOrder;
import com.bnmit.cafe.model.enums.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CafeOrderRepository extends JpaRepository<CafeOrder, Long> {

    @Query("SELECT DISTINCT o FROM CafeOrder o LEFT JOIN FETCH o.items i LEFT JOIN FETCH i.foodItem LEFT JOIN FETCH o.token LEFT JOIN FETCH o.payment LEFT JOIN FETCH o.timeSlot s LEFT JOIN FETCH s.menu LEFT JOIN FETCH o.student st LEFT JOIN FETCH st.user WHERE o.orderId = :orderId")
    Optional<CafeOrder> findDetailedById(@Param("orderId") Long orderId);

    @Query("SELECT DISTINCT o FROM CafeOrder o LEFT JOIN FETCH o.items i LEFT JOIN FETCH o.token LEFT JOIN FETCH o.payment LEFT JOIN FETCH o.timeSlot s LEFT JOIN FETCH s.menu LEFT JOIN FETCH o.student st LEFT JOIN FETCH st.user WHERE st.studentId = :studentId ORDER BY o.placedAt DESC")
    List<CafeOrder> findDetailedByStudentId(@Param("studentId") Long studentId);

    @Query("SELECT DISTINCT o FROM CafeOrder o LEFT JOIN FETCH o.items i LEFT JOIN FETCH o.token LEFT JOIN FETCH o.payment LEFT JOIN FETCH o.timeSlot s LEFT JOIN FETCH s.menu LEFT JOIN FETCH o.student st LEFT JOIN FETCH st.user WHERE o.serviceDate >= :fromDate ORDER BY o.serviceDate ASC, s.startTime ASC, o.placedAt ASC")
    List<CafeOrder> findDetailedFromDate(@Param("fromDate") LocalDate fromDate);

    @Query("SELECT DISTINCT o FROM CafeOrder o LEFT JOIN FETCH o.items i LEFT JOIN FETCH o.token LEFT JOIN FETCH o.payment LEFT JOIN FETCH o.timeSlot s LEFT JOIN FETCH s.menu LEFT JOIN FETCH o.student st LEFT JOIN FETCH st.user ORDER BY o.placedAt DESC")
    List<CafeOrder> findAllDetailed();

    @Query("SELECT DISTINCT o FROM CafeOrder o LEFT JOIN FETCH o.items i LEFT JOIN FETCH o.token t LEFT JOIN FETCH o.payment LEFT JOIN FETCH o.timeSlot s LEFT JOIN FETCH s.menu LEFT JOIN FETCH o.student st LEFT JOIN FETCH st.user WHERE UPPER(t.tokenNumber) = UPPER(:tokenNumber) AND (:serviceDate IS NULL OR o.serviceDate = :serviceDate) ORDER BY o.placedAt DESC")
    List<CafeOrder> findByTokenNumber(@Param("tokenNumber") String tokenNumber, @Param("serviceDate") LocalDate serviceDate);

    @Query("SELECT DISTINCT o FROM CafeOrder o LEFT JOIN FETCH o.items i LEFT JOIN FETCH o.token t LEFT JOIN FETCH o.payment LEFT JOIN FETCH o.timeSlot s LEFT JOIN FETCH s.menu LEFT JOIN FETCH o.student st LEFT JOIN FETCH st.user WHERE t.qrPayload = :qrPayload")
    Optional<CafeOrder> findByQrPayload(@Param("qrPayload") String qrPayload);

    long countByServiceDate(LocalDate serviceDate);
    long countByServiceDateAndStatusIn(LocalDate serviceDate, Collection<OrderStatus> statuses);
    long countByStatusIn(Collection<OrderStatus> statuses);
    List<CafeOrder> findByServiceDateBetween(LocalDate start, LocalDate end);
}
