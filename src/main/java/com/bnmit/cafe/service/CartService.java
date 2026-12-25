package com.bnmit.cafe.service;

import com.bnmit.cafe.dto.ApiDtos.CartDto;
import com.bnmit.cafe.dto.ApiDtos.CartItemDto;
import com.bnmit.cafe.exception.BusinessRuleException;
import com.bnmit.cafe.exception.ResourceNotFoundException;
import com.bnmit.cafe.model.CafeMenu;
import com.bnmit.cafe.model.CartItem;
import com.bnmit.cafe.model.FoodItem;
import com.bnmit.cafe.model.Student;
import com.bnmit.cafe.repository.CartItemRepository;
import com.bnmit.cafe.repository.FoodItemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
public class CartService {

    private final CartItemRepository cartItemRepository;
    private final FoodItemRepository foodItemRepository;

    public CartService(CartItemRepository cartItemRepository, FoodItemRepository foodItemRepository) {
        this.cartItemRepository = cartItemRepository;
        this.foodItemRepository = foodItemRepository;
    }

    @Transactional(readOnly = true)
    public CartDto getCart(Student student) {
        List<CartItem> rows = cartItemRepository.findByStudentStudentIdOrderByCartItemIdAsc(student.getStudentId());
        List<CartItemDto> items = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        int qtyTotal = 0;

        Set<String> timedMenuCodes = new TreeSet<>();

        for (CartItem row : rows) {
            FoodItem fi = foodItemRepository.findByIdWithMenus(row.getFoodItem().getFoodId()).orElse(row.getFoodItem());
            boolean available = fi.isAvailability() && !fi.isDiscontinued();
            BigDecimal lineTotal = fi.getPrice().multiply(BigDecimal.valueOf(row.getQuantity()));
            total = total.add(lineTotal);
            qtyTotal += row.getQuantity();

            List<String> menuCodes = fi.getMenus() == null ? List.of()
                    : fi.getMenus().stream().map(CafeMenu::getMenuCode).sorted().toList();

            boolean belongsToAlwaysAvailable = fi.getMenus() != null && fi.getMenus().stream()
                    .anyMatch(m -> m.isEnabled() && m.isAlwaysAvailable());

            if (!belongsToAlwaysAvailable && fi.getMenus() != null) {
                fi.getMenus().stream()
                        .filter(CafeMenu::isEnabled)
                        .map(CafeMenu::getMenuCode)
                        .forEach(timedMenuCodes::add);
            }

            items.add(new CartItemDto(
                    fi.getFoodId(),
                    fi.getName(),
                    fi.getPrice(),
                    row.getQuantity(),
                    lineTotal,
                    available,
                    fi.getCategory().getCategoryName(),
                    fi.getImageUrl(),
                    menuCodes
            ));
        }

        boolean mixed = timedMenuCodes.size() > 1;
        String requiredMenuCode;
        String hint;
        if (items.isEmpty()) {
            requiredMenuCode = "ANY";
            hint = "Add items from Morning (South Indian), Lunch (Chinese/North/South Indian), or Always-Available Snacks.";
        } else if (mixed) {
            requiredMenuCode = "MIXED";
            hint = "Your cart mixes items from " + String.join(" & ", timedMenuCodes)
                    + ". Please place separate orders for Morning and Lunch slots (Snacks can go in any order!).";
        } else if (timedMenuCodes.size() == 1) {
            requiredMenuCode = timedMenuCodes.iterator().next();
            hint = "Showing " + requiredMenuCode + " pickup slots. Always-available snacks can be included in this order!";
        } else {
            requiredMenuCode = "ANY";
            hint = "Only Always-Available Snacks selected — choose ANY open pickup slot today or tomorrow!";
        }

        return new CartDto(items, qtyTotal, total, requiredMenuCode, hint, mixed);
    }

    @Transactional
    public CartDto addItem(Student student, Long foodId, int quantity) {
        if (quantity < 1 || quantity > 30) {
            throw new BusinessRuleException("Quantity must be between 1 and 30.");
        }
        FoodItem food = foodItemRepository.findByIdWithMenus(foodId)
                .orElseThrow(() -> new ResourceNotFoundException("Food item not found"));
        if (food.isDiscontinued() || !food.isAvailability()) {
            throw new BusinessRuleException(food.getName() + " is currently unavailable.");
        }
        CartItem item = cartItemRepository
                .findByStudentStudentIdAndFoodItemFoodId(student.getStudentId(), foodId)
                .orElse(new CartItem(student, food, 0));
        int nextQty = Math.min(30, item.getQuantity() + quantity);
        item.setQuantity(nextQty);
        cartItemRepository.save(item);
        return getCart(student);
    }

    @Transactional
    public CartDto updateQuantity(Student student, Long foodId, int quantity) {
        if (quantity <= 0) {
            return removeItem(student, foodId);
        }
        if (quantity > 30) {
            throw new BusinessRuleException("Maximum quantity per item is 30.");
        }
        CartItem item = cartItemRepository
                .findByStudentStudentIdAndFoodItemFoodId(student.getStudentId(), foodId)
                .orElseThrow(() -> new ResourceNotFoundException("Item is not in your cart."));
        FoodItem food = foodItemRepository.findById(foodId)
                .orElseThrow(() -> new ResourceNotFoundException("Food item not found."));
        if (food.isDiscontinued() || !food.isAvailability()) {
            throw new BusinessRuleException(food.getName() + " is no longer available.");
        }
        item.setQuantity(quantity);
        cartItemRepository.save(item);
        return getCart(student);
    }

    @Transactional
    public CartDto removeItem(Student student, Long foodId) {
        cartItemRepository.deleteByStudentStudentIdAndFoodItemFoodId(student.getStudentId(), foodId);
        return getCart(student);
    }

    @Transactional
    public void clearCart(Student student) {
        cartItemRepository.deleteByStudentStudentId(student.getStudentId());
    }
}
