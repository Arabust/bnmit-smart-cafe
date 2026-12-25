package com.bnmit.cafe.repository;

import com.bnmit.cafe.model.Staff;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StaffRepository extends JpaRepository<Staff, Long> {
    Optional<Staff> findByUserId(Long userId);
    Optional<Staff> findByEmployeeIdIgnoreCase(String employeeId);
    boolean existsByEmployeeIdIgnoreCase(String employeeId);
    List<Staff> findAllByOrderByUserFullNameAsc();
}
