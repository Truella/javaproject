
package com.restaurant.service;

import com.restaurant.model.MenuCategory;
import com.restaurant.model.MenuItem;
import com.restaurant.repository.MenuRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public class DefaultMenuService implements MenuService {

    private final MenuRepository menus;

    public DefaultMenuService(MenuRepository menus) {
        this.menus = Objects.requireNonNull(menus, "menus");
    }

    @Override
    public MenuCategory addCategory(String name) {
        String cleanName = validateName(name, "Category");

        boolean alreadyExists = menus.findAllCategories().stream()
                .anyMatch(category -> category.getName().equalsIgnoreCase(cleanName));

        if (alreadyExists) {
            throw new IllegalArgumentException(
                    "Category already exists: " + cleanName);
        }

        MenuCategory category = new MenuCategory(cleanName);

        menus.saveCategory(category);

        return category;
    }

    @Override
    public MenuItem addItem(
            String categoryId,
            String name,
            BigDecimal price) {

        String cleanName = validateName(name, "Item");

        Objects.requireNonNull(price, "price");

        if (price.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(
                    "Menu item price cannot be negative");
        }

        MenuCategory category = menus.findCategoryById(categoryId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Category not found: " + categoryId));

        boolean alreadyExists = menus.findAllCategories().stream()
                .flatMap(existingCategory -> existingCategory.getItems().stream())
                .anyMatch(item -> item.getName().equalsIgnoreCase(cleanName));

        if (alreadyExists) {
            throw new IllegalArgumentException(
                    "Item already exists in this category: " + cleanName);
        }

        MenuItem item = new MenuItem(cleanName, price, category);

        category.addItem(item);

        menus.saveCategory(category);
        menus.saveItem(item);

        return item;
    }

    @Override
    public void removeItem(String itemId) {
        MenuItem item = menus.findItemById(itemId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Menu item not found: " + itemId));

        MenuCategory category = item.getCategory();

        if (category != null) {
            category.removeItem(item);
            menus.saveCategory(category);
        }

        menus.deleteItem(itemId);
    }

    @Override
    public List<MenuCategory> getCategories() {
        return menus.findAllCategories();
    }

    @Override
    public Optional<MenuItem> findItem(String id) {
        return menus.findItemById(id);
    }

    private String validateName(String name, String type) {
        Objects.requireNonNull(name, type + " name");

        String cleanName = name.trim();

        if (cleanName.isEmpty()) {
            throw new IllegalArgumentException(
                    type + " name cannot be empty");
        }

        return cleanName;
    }
}
