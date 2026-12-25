package com.bnmit.cafe.repository;

import com.bnmit.cafe.model.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Long> {
    Optional<Category> findByCategoryNameIgnoreCase(String name);
    List<Category> findAllByOrderByDisplayOrderAscCategoryNameAsc();
}
