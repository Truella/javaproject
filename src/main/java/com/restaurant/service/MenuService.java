package com.restaurant.service;

import com.restaurant.model.MenuCategory;
import com.restaurant.model.MenuItem;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Phase 0 contract. Implementation: Stream B. CLI/UI depend only on this interface. */
public interface MenuService {
  MenuCategory addCategory(String name);

  MenuItem addItem(String categoryId, String name, BigDecimal price);

  void removeItem(String itemId);

  List<MenuCategory> getCategories();

  Optional<MenuItem> findItem(String id);
}
