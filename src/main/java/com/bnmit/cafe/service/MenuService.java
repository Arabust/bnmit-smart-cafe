package com.bnmit.cafe.service;

import com.bnmit.cafe.dto.ApiDtos.*;
import com.bnmit.cafe.exception.BusinessRuleException;
import com.bnmit.cafe.exception.ResourceNotFoundException;
import com.bnmit.cafe.model.CafeMenu;
import com.bnmit.cafe.model.Category;
import com.bnmit.cafe.model.FoodItem;
import com.bnmit.cafe.repository.CafeMenuRepository;
import com.bnmit.cafe.repository.CategoryRepository;
import com.bnmit.cafe.repository.FoodItemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

@Service
public class MenuService {

    private final CafeMenuRepository menuRepository;
    private final FoodItemRepository foodItemRepository;
    private final CategoryRepository categoryRepository;
    private final CafeSettingsService settingsService;
    private final CafeClockService clockService;
    private final NotificationService notificationService;

    public MenuService(CafeMenuRepository menuRepository,
                       FoodItemRepository foodItemRepository,
                       CategoryRepository categoryRepository,
                       CafeSettingsService settingsService,
                       CafeClockService clockService,
                       NotificationService notificationService) {
        this.menuRepository = menuRepository;
        this.foodItemRepository = foodItemRepository;
        this.categoryRepository = categoryRepository;
        this.settingsService = settingsService;
        this.clockService = clockService;
        this.notificationService = notificationService;
    }

    @Transactional(readOnly = true)
    public MenusOverviewResponse getMenusOverview(boolean includeDiscontinued) {
        LocalDateTime now = clockService.now();
        LocalTime time = now.toLocalTime();
        DayOfWeek day = now.getDayOfWeek();

        LocalTime opening = settingsService.getTime(CafeSettingsService.KEY_OPENING_TIME, LocalTime.of(8, 0));
        LocalTime closing = settingsService.getTime(CafeSettingsService.KEY_CLOSING_TIME, LocalTime.of(18, 0));
        boolean cafeOpen = !time.isBefore(opening) && time.isBefore(closing);

        List<CafeMenu> menus = menuRepository.findAllWithItems();
        List<MenuDto> menuDtos = menus.stream()
                .map(m -> toMenuDto(m, time, day, cafeOpen, includeDiscontinued))
                .toList();

        List<CategoryDto> categories = categoryRepository.findAllByOrderByDisplayOrderAscCategoryNameAsc()
                .stream()
                .map(c -> new CategoryDto(c.getCategoryId(), c.getCategoryName(), c.getCuisineGroup(), c.getDisplayOrder()))
                .toList();

        return new MenusOverviewResponse(
                now.toString(),
                now.format(CafeClockService.DATE_FMT),
                now.format(CafeClockService.TIME_FMT),
                clockService.getZoneId().getId(),
                opening.format(CafeClockService.TIME_FMT),
                closing.format(CafeClockService.TIME_FMT),
                cafeOpen,
                menuDtos,
                categories
        );
    }

    @Transactional(readOnly = true)
    public List<FoodItemDto> listFoodItems(boolean includeDiscontinued) {
        List<FoodItem> items = includeDiscontinued
                ? foodItemRepository.findAllWithMenus()
                : foodItemRepository.findActiveWithMenus();
        return items.stream().map(this::toFoodDto).toList();
    }

    @Transactional
    public FoodItemDto createFoodItem(FoodItemRequest req) {
        Category category = categoryRepository.findById(req.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));

        FoodItem item = new FoodItem(
                req.getName().trim(),
                req.getDescription() == null ? "" : req.getDescription().trim(),
                req.getPrice(),
                category,
                req.getPrepTimeMinutes(),
                req.isFeatured(),
                normalizeImageUrl(req.getImageUrl())
        );
        item.setAvailability(req.isAvailability());
        item.setVegetarian(req.isVegetarian());
        item = foodItemRepository.save(item);

        assignMenusToItem(item, req.getMenuIds());
        FoodItem saved = foodItemRepository.findByIdWithMenus(item.getFoodId()).orElse(item);
        FoodItemDto dto = toFoodDto(saved);
        notificationService.broadcastMenuAvailabilityChange(Map.of("action", "ITEM_CREATED", "item", dto));
        return dto;
    }

    @Transactional
    public FoodItemDto updateFoodItem(Long foodId, FoodItemRequest req) {
        FoodItem item = foodItemRepository.findByIdWithMenus(foodId)
                .orElseThrow(() -> new ResourceNotFoundException("Food item not found"));
        Category category = categoryRepository.findById(req.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));

        item.setName(req.getName().trim());
        item.setDescription(req.getDescription() == null ? "" : req.getDescription().trim());
        item.setPrice(req.getPrice());
        item.setAvailability(req.isAvailability());
        item.setVegetarian(req.isVegetarian());
        item.setFeatured(req.isFeatured());
        item.setPrepTimeMinutes(req.getPrepTimeMinutes());
        if (req.getImageUrl() != null && !req.getImageUrl().isBlank()) {
            item.setImageUrl(normalizeImageUrl(req.getImageUrl()));
        }
        item.setCategory(category);
        foodItemRepository.save(item);

        if (req.getMenuIds() != null) {
            assignMenusToItem(item, req.getMenuIds());
        }

        FoodItem saved = foodItemRepository.findByIdWithMenus(foodId).orElse(item);
        FoodItemDto dto = toFoodDto(saved);
        notificationService.broadcastMenuAvailabilityChange(Map.of("action", "ITEM_UPDATED", "item", dto));
        return dto;
    }

    @Transactional
    public FoodItemDto toggleAvailability(Long foodId, boolean available) {
        FoodItem item = foodItemRepository.findByIdWithMenus(foodId)
                .orElseThrow(() -> new ResourceNotFoundException("Food item not found"));
        if (item.isDiscontinued()) {
            throw new BusinessRuleException("Discontinued items cannot be marked available.");
        }
        item.setAvailability(available);
        foodItemRepository.save(item);
        FoodItemDto dto = toFoodDto(item);
        notificationService.broadcastMenuAvailabilityChange(Map.of(
                "action", "AVAILABILITY_CHANGED",
                "foodId", foodId,
                "availability", available,
                "itemName", item.getName()
        ));
        return dto;
    }

    @Transactional
    public void discontinueFoodItem(Long foodId) {
        FoodItem item = foodItemRepository.findById(foodId)
                .orElseThrow(() -> new ResourceNotFoundException("Food item not found"));
        item.setDiscontinued(true);
        item.setAvailability(false);
        foodItemRepository.save(item);
        notificationService.broadcastMenuAvailabilityChange(Map.of("action", "ITEM_REMOVED", "foodId", foodId));
    }

    @Transactional
    public MenuDto createMenu(MenuUpdateRequest req) {
        if (req.getMenuCode() == null || req.getMenuCode().isBlank()) {
            throw new BusinessRuleException("Menu code is required.");
        }
        if (menuRepository.existsByMenuCodeIgnoreCase(req.getMenuCode().trim())) {
            throw new BusinessRuleException("A menu with code " + req.getMenuCode() + " already exists.");
        }
        if (!req.isAlwaysAvailable() && !req.getEndTime().isAfter(req.getStartTime())) {
            throw new BusinessRuleException("End time must be after start time.");
        }
        CafeMenu menu = new CafeMenu(
                req.getMenuCode().trim().toUpperCase(),
                req.getMenuName().trim(),
                req.getSubtitle() == null ? "" : req.getSubtitle().trim(),
                req.getTokenPrefix().trim().toUpperCase(),
                req.getStartTime(),
                req.getEndTime(),
                req.isAlwaysAvailable(),
                req.getDisplayOrder()
        );
        menu.setActiveDays(req.getActiveDays());
        menu.setPreOrderAllowed(req.isPreOrderAllowed());
        menu.setEnabled(req.isEnabled());
        menu = menuRepository.save(menu);
        notificationService.broadcastMenuAvailabilityChange(Map.of("action", "MENU_UPDATED", "menuCode", menu.getMenuCode()));
        return toMenuDto(menu, clockService.currentTime(), clockService.currentDay(), true, false);
    }

    @Transactional
    public MenuDto updateMenu(Long menuId, MenuUpdateRequest req) {
        CafeMenu menu = menuRepository.findById(menuId)
                .orElseThrow(() -> new ResourceNotFoundException("Menu not found"));
        if (!req.isAlwaysAvailable() && !req.getEndTime().isAfter(req.getStartTime())) {
            throw new BusinessRuleException("End time must be after start time.");
        }
        menu.setMenuName(req.getMenuName().trim());
        menu.setSubtitle(req.getSubtitle() == null ? "" : req.getSubtitle().trim());
        menu.setTokenPrefix(req.getTokenPrefix().trim().toUpperCase());
        menu.setStartTime(req.getStartTime());
        menu.setEndTime(req.getEndTime());
        menu.setAlwaysAvailable(req.isAlwaysAvailable());
        menu.setActiveDays(req.getActiveDays() == null || req.getActiveDays().isBlank()
                ? "MON,TUE,WED,THU,FRI,SAT,SUN" : req.getActiveDays().trim().toUpperCase());
        menu.setPreOrderAllowed(req.isPreOrderAllowed());
        menu.setEnabled(req.isEnabled());
        menu.setDisplayOrder(req.getDisplayOrder());
        menuRepository.save(menu);

        CafeMenu refreshed = menuRepository.findByMenuCodeWithItems(menu.getMenuCode()).orElse(menu);
        LocalDateTime now = clockService.now();
        notificationService.broadcastMenuAvailabilityChange(Map.of("action", "MENU_UPDATED", "menuCode", menu.getMenuCode()));
        return toMenuDto(refreshed, now.toLocalTime(), now.getDayOfWeek(), true, false);
    }

    @Transactional
    public CategoryDto createCategory(String name, String cuisineGroup, int displayOrder) {
        if (name == null || name.isBlank()) {
            throw new BusinessRuleException("Category name is required");
        }
        if (categoryRepository.findByCategoryNameIgnoreCase(name.trim()).isPresent()) {
            throw new BusinessRuleException("Category already exists");
        }
        Category c = categoryRepository.save(new Category(name.trim(), cuisineGroup == null ? "" : cuisineGroup.trim(), displayOrder));
        return new CategoryDto(c.getCategoryId(), c.getCategoryName(), c.getCuisineGroup(), c.getDisplayOrder());
    }

    @Transactional(readOnly = true)
    public List<CategoryDto> listCategories() {
        return categoryRepository.findAllByOrderByDisplayOrderAscCategoryNameAsc().stream()
                .map(c -> new CategoryDto(c.getCategoryId(), c.getCategoryName(), c.getCuisineGroup(), c.getDisplayOrder()))
                .toList();
    }

    public boolean isItemCompatibleWithSlotMenu(FoodItem item, CafeMenu slotMenu) {
        if (item.getMenus() == null || item.getMenus().isEmpty()) {
            return false;
        }
        for (CafeMenu m : item.getMenus()) {
            if (!m.isEnabled()) {
                continue;
            }
            // User spec: Snacks ("alwaysAvailable") can be ordered in ANY active/upcoming pickup slot
            if (m.isAlwaysAvailable()) {
                return true;
            }
            if (m.getMenuId().equals(slotMenu.getMenuId())) {
                return true;
            }
        }
        return false;
    }

    private void assignMenusToItem(FoodItem item, List<Long> menuIds) {
        List<CafeMenu> allMenus = menuRepository.findAllWithItems();
        Set<Long> targetIds = menuIds == null ? Set.of() : new HashSet<>(menuIds);
        for (CafeMenu menu : allMenus) {
            boolean contains = menu.getItems().stream().anyMatch(fi -> fi.getFoodId().equals(item.getFoodId()));
            if (targetIds.contains(menu.getMenuId()) && !contains) {
                menu.getItems().add(item);
                menuRepository.save(menu);
            } else if (!targetIds.contains(menu.getMenuId()) && contains) {
                menu.getItems().removeIf(fi -> fi.getFoodId().equals(item.getFoodId()));
                menuRepository.save(menu);
            }
        }
    }

    private String normalizeImageUrl(String raw) {
        if (raw == null || raw.isBlank()) {
            return "/images/dish-snacks.svg";
        }
        return raw.trim();
    }

    public MenuDto toMenuDto(CafeMenu m, LocalTime time, DayOfWeek day, boolean cafeOpen, boolean includeDiscontinued) {
        String liveStatus;
        String liveLabel;
        boolean immediateEligible = false;

        if (!m.isEnabled()) {
            liveStatus = "DISABLED";
            liveLabel = "Disabled";
        } else if (m.isAlwaysAvailable()) {
            liveStatus = "ALWAYS_AVAILABLE";
            liveLabel = "Always Available";
            immediateEligible = true;
        } else if (m.isActiveAt(time, day)) {
            liveStatus = "ACTIVE";
            liveLabel = "Serving Now";
            immediateEligible = true;
        } else if (m.isActiveOnDay(day) && time.isBefore(m.getStartTime())) {
            liveStatus = "UPCOMING";
            liveLabel = "Starts at " + m.getStartTime().format(CafeClockService.TIME_FMT);
        } else {
            liveStatus = "CLOSED";
            liveLabel = m.isPreOrderAllowed() ? "Pre-Order Next Day" : "Closed for Today";
        }

        List<FoodItemDto> items = m.getItems().stream()
                .filter(fi -> includeDiscontinued || !fi.isDiscontinued())
                .sorted(Comparator.comparingInt((FoodItem fi) -> fi.getCategory().getDisplayOrder())
                        .thenComparing(FoodItem::getName))
                .map(this::toFoodDto)
                .toList();

        return new MenuDto(
                m.getMenuId(),
                m.getMenuCode(),
                m.getMenuName(),
                m.getSubtitle(),
                m.getTokenPrefix(),
                m.getStartTime().toString(),
                m.getEndTime().toString(),
                m.isAlwaysAvailable() ? "All Day" : m.getStartTime().format(CafeClockService.TIME_FMT),
                m.isAlwaysAvailable() ? "Open Hours" : m.getEndTime().format(CafeClockService.TIME_FMT),
                m.isAlwaysAvailable(),
                m.getActiveDays(),
                m.isPreOrderAllowed(),
                m.isEnabled(),
                m.getDisplayOrder(),
                liveStatus,
                liveLabel,
                immediateEligible,
                items
        );
    }

    public FoodItemDto toFoodDto(FoodItem fi) {
        List<String> menuCodes = fi.getMenus() == null ? List.of()
                : fi.getMenus().stream().map(CafeMenu::getMenuCode).sorted().toList();
        return new FoodItemDto(
                fi.getFoodId(),
                fi.getName(),
                fi.getDescription(),
                fi.getPrice(),
                fi.isAvailability(),
                fi.isDiscontinued(),
                fi.isVegetarian(),
                fi.isFeatured(),
                fi.getPrepTimeMinutes(),
                fi.getImageUrl(),
                fi.getCategory().getCategoryId(),
                fi.getCategory().getCategoryName(),
                fi.getCategory().getCuisineGroup(),
                menuCodes
        );
    }
}
