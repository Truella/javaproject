package com.restaurant.repository;

import com.restaurant.model.MenuCategory;
import com.restaurant.model.MenuItem;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryMenuRepository implements MenuRepository {
  private final Map<String, MenuCategory> categories = new LinkedHashMap<>();
  private final Map<String, MenuItem> items = new LinkedHashMap<>();

  @Override
  public void saveCategory(MenuCategory category) {
    if (category == null) {
      throw new IllegalArgumentException("category must not be null");
    }
    categories.put(category.getId(), category);
  }

  @Override
  public Optional<MenuCategory> findCategoryById(String id) {
    return Optional.ofNullable(categories.get(id));
  }

  @Override
  public List<MenuCategory> findAllCategories() {
    return List.copyOf(categories.values());
  }

  @Override
  public void deleteCategory(String id) {
    MenuCategory category = categories.remove(id);
    if (category != null) {
      for (MenuItem item : List.copyOf(category.getItems())) {
        category.removeItem(item);
        items.remove(item.getId());
      }
    }
  }

  @Override
  public void saveItem(MenuItem item) {
    if (item == null) {
      throw new IllegalArgumentException("item must not be null");
    }
    items.put(item.getId(), item);
    if (item.getCategory() != null) {
      item.getCategory().addItem(item);
      categories.put(item.getCategory().getId(), item.getCategory());
    }
  }

  @Override
  public Optional<MenuItem> findItemById(String id) {
    return Optional.ofNullable(items.get(id));
  }

  @Override
  public void deleteItem(String id) {
    MenuItem item = items.remove(id);
    if (item != null && item.getCategory() != null) {
      item.getCategory().removeItem(item);
    }
  }
}
