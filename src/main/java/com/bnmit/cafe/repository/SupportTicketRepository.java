package com.bnmit.cafe.repository;

import com.bnmit.cafe.model.SupportTicket;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SupportTicketRepository extends JpaRepository<SupportTicket, Long> {

    @Query("SELECT DISTINCT t FROM SupportTicket t LEFT JOIN FETCH t.messages LEFT JOIN FETCH t.student st LEFT JOIN FETCH st.user LEFT JOIN FETCH t.order LEFT JOIN FETCH t.assignedStaff WHERE st.studentId = :studentId ORDER BY t.updatedAt DESC")
    List<SupportTicket> findDetailedByStudentId(@Param("studentId") Long studentId);

    @Query("SELECT DISTINCT t FROM SupportTicket t LEFT JOIN FETCH t.messages LEFT JOIN FETCH t.student st LEFT JOIN FETCH st.user LEFT JOIN FETCH t.order LEFT JOIN FETCH t.assignedStaff ORDER BY t.updatedAt DESC")
    List<SupportTicket> findAllDetailed();

    @Query("SELECT DISTINCT t FROM SupportTicket t LEFT JOIN FETCH t.messages LEFT JOIN FETCH t.student st LEFT JOIN FETCH st.user LEFT JOIN FETCH t.order LEFT JOIN FETCH t.assignedStaff WHERE t.ticketId = :ticketId")
    Optional<SupportTicket> findDetailedById(@Param("ticketId") Long ticketId);
}
