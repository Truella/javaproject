package com.restaurant.model;

import java.util.Objects;
import java.util.UUID;

/** One line on an order: a menu item, quantity, and optional note. */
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
    this.quantity = quantity;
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
    this.quantity = quantity;
  }

  public String getNote() {
    return note;
  }

  public void setNote(String note) {
    this.note = note == null ? "" : note;
  }

  // TODO(Stream A, A1): quantity rules, merge-duplicate-items handled by Order/OrderService.
}
