package com.restaurant.model;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/** A single sellable item. Belongs to exactly one {@link MenuCategory}. */
public class MenuItem {
  private final String id;
  private String name;
  private BigDecimal price;
  private MenuCategory category;

  public MenuItem(String name, BigDecimal price, MenuCategory category) {
    this.id = UUID.randomUUID().toString();
    this.name = Objects.requireNonNull(name, "name");
    this.price = Objects.requireNonNull(price, "price");
    this.category = Objects.requireNonNull(category, "category");
  }

  public MenuItem(String id, String name, BigDecimal price, MenuCategory category) {
    this.id = Objects.requireNonNull(id, "id");
    this.name = Objects.requireNonNull(name, "name");
    this.price = Objects.requireNonNull(price, "price");
    this.category = Objects.requireNonNull(category, "category");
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

  public BigDecimal getPrice() {
    return price;
  }

  public void setPrice(BigDecimal price) {
    this.price = Objects.requireNonNull(price, "price");
  }

  public MenuCategory getCategory() {
    return category;
  }

  public void setCategory(MenuCategory category) {
    this.category = Objects.requireNonNull(category, "category");
  }

  // TODO(Stream B, B1): validation (no negative prices) lives in MenuService, not here.
}
