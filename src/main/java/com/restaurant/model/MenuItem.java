
package com.restaurant.model;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

public class MenuItem {
  private final String id;
  private String name;
  private BigDecimal price;
  private MenuCategory category;

  // Constructor with category
  public MenuItem(String name, BigDecimal price, MenuCategory category) {
    this(UUID.randomUUID().toString(), name, price, category);
  }

  // Constructor with ID
  public MenuItem(String id, String name, BigDecimal price, MenuCategory category) {
    this.id = Objects.requireNonNull(id, "id");
    setName(name);
    setPrice(price);
    this.category = category;
  }

  // Constructor without category
  public MenuItem(String name, BigDecimal price) {
    this(UUID.randomUUID().toString(), name, price, null);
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

  public BigDecimal getPrice() {
    return price;
  }

  public void setPrice(BigDecimal price) {
    Objects.requireNonNull(price, "price");
    if (price.compareTo(BigDecimal.ZERO) < 0) {
      throw new IllegalArgumentException("price must not be negative");
    }
    this.price = price;
  }

  public MenuCategory getCategory() {
    return category;
  }

  public void setCategory(MenuCategory category) {
    this.category = category;
  }
}
