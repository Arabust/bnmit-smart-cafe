package com.bnmit.cafe.repository;

import com.bnmit.cafe.model.CartItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {
    List<CartItem> findByStudentStudentIdOrderByCartItemIdAsc(Long studentId);
    Optional<CartItem> findByStudentStudentIdAndFoodItemFoodId(Long studentId, Long foodId);
    void deleteByStudentStudentId(Long studentId);
    void deleteByStudentStudentIdAndFoodItemFoodId(Long studentId, Long foodId);
}
