package com.restaurant.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * An order for one table. Composes {@link OrderLine}s.
 * Stream A owns the behaviour; Phase 0 is the skeleton only.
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

  /** Unmodifiable view; mutate via Stream A's OrderService. */
  public List<OrderLine> getLines() {
    return Collections.unmodifiableList(lines);
  }

  public OrderStatus getStatus() {
    return status;
  }

  public void setStatus(OrderStatus status) {
    this.status = Objects.requireNonNull(status, "status");
  }

  public LocalDateTime getCreatedAt() {
    return createdAt;
  }

  // TODO(Stream A, A1/A2): addLine, merge duplicates, removeLine, change quantity,
  // status transitions OPEN -> SERVED -> PAID.
}
