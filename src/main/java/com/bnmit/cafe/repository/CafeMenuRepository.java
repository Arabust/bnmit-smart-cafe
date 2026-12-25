package com.bnmit.cafe.repository;

import com.bnmit.cafe.model.CafeMenu;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface CafeMenuRepository extends JpaRepository<CafeMenu, Long> {
    Optional<CafeMenu> findByMenuCodeIgnoreCase(String menuCode);
    boolean existsByMenuCodeIgnoreCase(String menuCode);
    List<CafeMenu> findAllByOrderByDisplayOrderAscMenuNameAsc();

    @Query("SELECT DISTINCT m FROM CafeMenu m LEFT JOIN FETCH m.items i LEFT JOIN FETCH i.category ORDER BY m.displayOrder ASC, m.menuName ASC")
    List<CafeMenu> findAllWithItems();

    @Query("SELECT DISTINCT m FROM CafeMenu m LEFT JOIN FETCH m.items i LEFT JOIN FETCH i.category WHERE UPPER(m.menuCode) = UPPER(:code)")
    Optional<CafeMenu> findByMenuCodeWithItems(String code);
}
