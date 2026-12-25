package com.bnmit.cafe.model;

import jakarta.persistence.*;

@Entity
@Table(name = "categories")
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "category_id")
    private Long categoryId;

    @Column(name = "category_name", nullable = false, unique = true, length = 80)
    private String categoryName;

    @Column(name = "cuisine_group", length = 60)
    private String cuisineGroup;

    @Column(name = "display_order", nullable = false)
    private int displayOrder = 0;

    public Category() {
    }

    public Category(String categoryName, String cuisineGroup, int displayOrder) {
        this.categoryName = categoryName;
        this.cuisineGroup = cuisineGroup;
        this.displayOrder = displayOrder;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Long categoryId) {
        this.categoryId = categoryId;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public String getCuisineGroup() {
        return cuisineGroup;
    }

    public void setCuisineGroup(String cuisineGroup) {
        this.cuisineGroup = cuisineGroup;
    }

    public int getDisplayOrder() {
        return displayOrder;
    }

    public void setDisplayOrder(int displayOrder) {
        this.displayOrder = displayOrder;
    }
}
