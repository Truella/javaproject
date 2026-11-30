package com.restaurant.model;

import java.util.Objects;

/**
 * A physical table. Identified by its human-visible {@code tableNumber}.
 * Holds no direct Order reference in Phase 0; Stream A wires the Table &lt;-&gt; Order
 * association (one active order + history) against the repository layer.
 */
public class Table {
  private final int tableNumber;
  private int capacity;
  private TableStatus status;

  public Table(int tableNumber, int capacity) {
    this(tableNumber, capacity, TableStatus.AVAILABLE);
  }

  public Table(int tableNumber, int capacity, TableStatus status) {
    this.tableNumber = tableNumber;
    this.capacity = capacity;
    this.status = Objects.requireNonNull(status, "status");
  }

  public int getTableNumber() {
    return tableNumber;
  }

  public int getCapacity() {
    return capacity;
  }

  public void setCapacity(int capacity) {
    this.capacity = capacity;
  }

  public TableStatus getStatus() {
    return status;
  }

  public void setStatus(TableStatus status) {
    this.status = Objects.requireNonNull(status, "status");
  }

  // TODO(Stream C, C1): status transitions + capacity checks.
  // TODO(Stream A, A2): active-order association (via OrderService/OrderRepository).
}
