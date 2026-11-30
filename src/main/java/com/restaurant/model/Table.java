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
    if (tableNumber <= 0) {
      throw new IllegalArgumentException("Table number must be positive");
    }
    if (capacity <= 0) {
      throw new IllegalArgumentException("Table capacity must be positive");
    }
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
    if (capacity <= 0) {
      throw new IllegalArgumentException("Table capacity must be positive");
    }
    this.capacity = capacity;
  }

  public TableStatus getStatus() {
    return status;
  }

  public void setStatus(TableStatus status) {
    transitionTo(Objects.requireNonNull(status, "status"));
  }

  public boolean canAccommodate(int partySize) {
    if (partySize <= 0) {
      throw new IllegalArgumentException("Party size must be positive");
    }
    return capacity >= partySize;
  }

  public void reserve() {
    transitionTo(TableStatus.RESERVED);
  }

  public void seat() {
    transitionTo(TableStatus.OCCUPIED);
  }

  public void release() {
    transitionTo(TableStatus.AVAILABLE);
  }

  private void transitionTo(TableStatus next) {
    boolean allowed =
        status == next
            || (status == TableStatus.AVAILABLE
                && (next == TableStatus.RESERVED || next == TableStatus.OCCUPIED))
            || (status == TableStatus.RESERVED
                && (next == TableStatus.AVAILABLE || next == TableStatus.OCCUPIED))
            || (status == TableStatus.OCCUPIED && next == TableStatus.AVAILABLE);
    if (!allowed) {
      throw new IllegalStateException("Cannot change table status from " + status + " to " + next);
    }
    this.status = next;
  }

  // TODO(Stream A, A2): active-order association (via OrderService/OrderRepository).
}
