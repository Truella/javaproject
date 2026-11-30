package com.restaurant.model;

import java.util.Objects;
import java.util.UUID;

/** One line on an order: a menu item, quantity, and optional note. Quantity is always > 0. */
public class OrderLine {
  private final String id;
  private MenuItem item;
  private int quantity;
  private String note;

  public OrderLine(MenuItem item, int quantity, String note) {
    this(UUID.randomUUID().toString(), item, quantity, note);
  }

  public OrderLine(String id, MenuItem item, int quantity, String note) {
    this.id = Objects.requireNonNull(id, "id");
    this.item = Objects.requireNonNull(item, "item");
    setQuantity(quantity);
    this.note = note == null ? "" : note;
  }

  public String getId() {
    return id;
  }

  public MenuItem getItem() {
    return item;
  }

  public void setItem(MenuItem item) {
    this.item = Objects.requireNonNull(item, "item");
  }

  public int getQuantity() {
    return quantity;
  }

  public void setQuantity(int quantity) {
    if (quantity <= 0) {
      throw new IllegalArgumentException("quantity must be > 0, was " + quantity);
    }
    this.quantity = quantity;
  }

  public String getNote() {
    return note;
  }

  public void setNote(String note) {
    this.note = note == null ? "" : note;
  }
}
