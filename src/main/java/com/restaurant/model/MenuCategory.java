package com.restaurant.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Groups menu items (Starters, Mains, Drinks, Desserts).
 * Bidirectional with {@link MenuItem}: adding an item here sets the item's category.
 * Stream B owns the behaviour; Phase 0 is the skeleton only.
 */
public class MenuCategory {
  private final String id;
  private String name;
  private final List<MenuItem> items = new ArrayList<>();

  public MenuCategory(String name) {
    this.id = UUID.randomUUID().toString();
    this.name = Objects.requireNonNull(name, "name");
  }

  public MenuCategory(String id, String name) {
    this.id = Objects.requireNonNull(id, "id");
    this.name = Objects.requireNonNull(name, "name");
  }

  public String getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = Objects.requireNonNull(name, "name");
  }

  /** Unmodifiable view; mutate via Stream B's MenuService / addItem. */
  public List<MenuItem> getItems() {
    return Collections.unmodifiableList(items);
  }

  // TODO(Stream B, B1): addItem/removeItem keeping the bidirectional link in sync.
}
