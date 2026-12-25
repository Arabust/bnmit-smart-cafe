package com.bnmit.cafe.repository;

import com.bnmit.cafe.model.TimeSlot;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

public interface TimeSlotRepository extends JpaRepository<TimeSlot, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM TimeSlot s WHERE s.slotId = :slotId")
    Optional<TimeSlot> findByIdForUpdate(@Param("slotId") Long slotId);

    List<TimeSlot> findByServiceDateOrderByStartTimeAsc(LocalDate serviceDate);

    List<TimeSlot> findByServiceDateBetweenOrderByServiceDateAscStartTimeAsc(LocalDate start, LocalDate end);

    List<TimeSlot> findByServiceDateAndMenuMenuIdOrderByStartTimeAsc(LocalDate serviceDate, Long menuId);

    Optional<TimeSlot> findByMenuMenuIdAndServiceDateAndStartTime(Long menuId, LocalDate serviceDate, LocalTime startTime);

    boolean existsByMenuMenuIdAndServiceDateAndStartTime(Long menuId, LocalDate serviceDate, LocalTime startTime);
}
