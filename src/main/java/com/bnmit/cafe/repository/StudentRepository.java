package com.bnmit.cafe.repository;

import com.bnmit.cafe.model.Student;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StudentRepository extends JpaRepository<Student, Long> {
    Optional<Student> findByUserId(Long userId);
    Optional<Student> findByUserEmailIgnoreCase(String email);
    Optional<Student> findByUsnIgnoreCase(String usn);
    boolean existsByUsnIgnoreCase(String usn);
    List<Student> findAllByOrderByUserFullNameAsc();
}
