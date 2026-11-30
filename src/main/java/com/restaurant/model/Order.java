package com.restaurant.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * An order for one table. Composes {@link OrderLine}s (Stream A, A1).
 *
 * <p>Encapsulation: lines mutate only through {@link #addLine}, {@link #removeLine} and
 * {@link #changeQuantity}. Status moves {@code OPEN -> SERVED -> PAID}; {@code OPEN -> PAID}
 * is allowed as a fast path. Use {@link #setStatus} only for persistence rehydration.
 */
public class Order {
  private final String id;
  private final int tableNumber;
  private final List<OrderLine> lines = new ArrayList<>();
  private OrderStatus status;
  private final LocalDateTime createdAt;

  public Order(int tableNumber) {
    this(UUID.randomUUID().toString(), tableNumber, OrderStatus.OPEN, LocalDateTime.now());
  }

  public Order(String id, int tableNumber, OrderStatus status, LocalDateTime createdAt) {
    this.id = Objects.requireNonNull(id, "id");
    this.tableNumber = tableNumber;
    this.status = Objects.requireNonNull(status, "status");
    this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
  }

  public String getId() {
    return id;
  }

  public int getTableNumber() {
    return tableNumber;
  }

  /** Unmodifiable view; mutate via {@link #addLine}, {@link #removeLine}, {@link #changeQuantity}. */
  public List<OrderLine> getLines() {
    return Collections.unmodifiableList(lines);
  }

  public OrderStatus getStatus() {
    return status;
  }

  /** Raw setter for persistence rehydration only; prefer {@link #markServed}/{@link #markPaid}. */
  public void setStatus(OrderStatus status) {
    this.status = Objects.requireNonNull(status, "status");
  }

  public LocalDateTime getCreatedAt() {
    return createdAt;
  }

  /** Adds a line, merging with an existing line for the same item id + note. */
  public OrderLine addLine(MenuItem item, int quantity, String note) {
    requireOpen();
    Objects.requireNonNull(item, "item");
    if (quantity <= 0) {
      throw new IllegalArgumentException("quantity must be > 0, was " + quantity);
    }
    String normNote = note == null ? "" : note;
    for (OrderLine line : lines) {
      if (line.getItem().getId().equals(item.getId()) && line.getNote().equals(normNote)) {
        line.setQuantity(line.getQuantity() + quantity);
        return line;
      }
    }
    OrderLine created = new OrderLine(item, quantity, normNote);
    lines.add(created);
    return created;
  }

  /** Removes a line; throws IllegalArgumentException if the line id is unknown. */
  public void removeLine(String lineId) {
    requireOpen();
    Objects.requireNonNull(lineId, "lineId");
    boolean removed = lines.removeIf(l -> l.getId().equals(lineId));
    if (!removed) {
      throw new IllegalArgumentException("unknown line id: " + lineId);
    }
  }

  /**
   * Changes a line's quantity. {@code newQuantity == 0} removes the line;
   * negative values throw IllegalArgumentException.
   */
  public void changeQuantity(String lineId, int newQuantity) {
    requireOpen();
    Objects.requireNonNull(lineId, "lineId");
    if (newQuantity < 0) {
      throw new IllegalArgumentException("quantity must be >= 0, was " + newQuantity);
    }
    OrderLine line = findLine(lineId)
        .orElseThrow(() -> new IllegalArgumentException("unknown line id: " + lineId));
    if (newQuantity == 0) {
      lines.remove(line);
    } else {
      line.setQuantity(newQuantity);
    }
  }

  public Optional<OrderLine> findLine(String lineId) {
    Objects.requireNonNull(lineId, "lineId");
    return lines.stream().filter(l -> l.getId().equals(lineId)).findFirst();
  }

  /** OPEN -> SERVED. */
  public void markServed() {
    if (status != OrderStatus.OPEN) {
      throw new IllegalStateException("only OPEN orders can be marked SERVED, was " + status);
    }
    status = OrderStatus.SERVED;
  }

  /** OPEN| SERVED -> PAID (OPEN -> PAID is the fast path when nothing needs serving). */
  public void markPaid() {
    if (status != OrderStatus.OPEN && status != OrderStatus.SERVED) {
      throw new IllegalStateException("only OPEN or SERVED orders can be marked PAID, was " + status);
    }
    status = OrderStatus.PAID;
  }

  /** True while the order can still take lines: OPEN only. SERVED is locked, PAID is closed. */
  public boolean isActive() {
    return status == OrderStatus.OPEN;
  }

  private void requireOpen() {
    if (status != OrderStatus.OPEN) {
      throw new IllegalStateException("order is " + status + ", only OPEN orders can change");
    }
  }
}
