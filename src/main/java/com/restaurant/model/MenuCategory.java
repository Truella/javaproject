
package com.restaurant.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class MenuCategory {
  private final String id;
  private String name;
  private final List<MenuItem> items = new ArrayList<>();

  public MenuCategory(String name) {
    this(UUID.randomUUID().toString(), name);
  }

  public MenuCategory(String id, String name) {
    this.id = Objects.requireNonNull(id, "id");
    setName(name);
  }

  public String getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    Objects.requireNonNull(name, "name");
    if (name.trim().isEmpty()) {
      throw new IllegalArgumentException("name must not be blank");
    }
    this.name = name.trim();
  }

  public List<MenuItem> getItems() {
    return Collections.unmodifiableList(items);
  }

  public void addItem(MenuItem item) {
    Objects.requireNonNull(item, "item");

    if (items.contains(item)) {
      return;
    }

    MenuCategory previousCategory = item.getCategory();

    if (previousCategory != null && previousCategory != this) {
      previousCategory.removeItem(item);
    }

    items.add(item);
    item.setCategory(this);
  }

  public void removeItem(MenuItem item) {
    if (item == null) {
      return;
    }

    if (items.remove(item) && item.getCategory() == this) {
      item.setCategory(null);
    }
  }
}
