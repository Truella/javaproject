package com.restaurant.repository;

import com.restaurant.model.MenuCategory;
import com.restaurant.model.MenuItem;
import java.util.List;
import java.util.Optional;

/** Phase 0 contract. In-memory impl (B3) first, then file-based (B4). Owner: Stream B. */
public interface MenuRepository {
  void saveCategory(MenuCategory category);

  Optional<MenuCategory> findCategoryById(String id);

  List<MenuCategory> findAllCategories();

  void deleteCategory(String id);

  void saveItem(MenuItem item);

  Optional<MenuItem> findItemById(String id);

  void deleteItem(String id);
}
