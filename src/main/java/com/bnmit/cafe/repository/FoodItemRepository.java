package com.bnmit.cafe.repository;

import com.bnmit.cafe.model.FoodItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface FoodItemRepository extends JpaRepository<FoodItem, Long> {
    List<FoodItem> findByDiscontinuedFalseOrderByCategoryDisplayOrderAscNameAsc();
    List<FoodItem> findAllByOrderByCategoryDisplayOrderAscNameAsc();
    Optional<FoodItem> findByNameIgnoreCase(String name);

    @Query("SELECT DISTINCT f FROM FoodItem f LEFT JOIN FETCH f.menus m LEFT JOIN FETCH f.category c WHERE f.discontinued = false ORDER BY c.displayOrder ASC, f.name ASC")
    List<FoodItem> findActiveWithMenus();

    @Query("SELECT DISTINCT f FROM FoodItem f LEFT JOIN FETCH f.menus m LEFT JOIN FETCH f.category c WHERE f.foodId = :foodId")
    Optional<FoodItem> findByIdWithMenus(Long foodId);

    @Query("SELECT DISTINCT f FROM FoodItem f LEFT JOIN FETCH f.menus m LEFT JOIN FETCH f.category c ORDER BY c.displayOrder ASC, f.name ASC")
    List<FoodItem> findAllWithMenus();
}
