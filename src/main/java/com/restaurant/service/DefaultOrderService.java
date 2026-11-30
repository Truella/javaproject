package com.restaurant.service;

import com.restaurant.exception.ItemNotFoundException;
import com.restaurant.exception.OrderNotFoundException;
import com.restaurant.exception.TableUnavailableException;
import com.restaurant.model.MenuItem;
import com.restaurant.model.Order;
import com.restaurant.model.OrderLine;
import com.restaurant.repository.MenuRepository;
import com.restaurant.repository.OrderRepository;
import com.restaurant.repository.TableRepository;
import java.util.Objects;
import java.util.Optional;

/**
 * Stream A (A6). Enforces the Table &lt;-&gt; Order association (A2): at most one
 * non-PAID order per table — checked via {@link OrderRepository#findActiveByTable}.
 * Order history is implicit: orders are never deleted, see {@code findByTable}.
 */
public class DefaultOrderService implements OrderService {
  private final OrderRepository orders;
  private final MenuRepository menus;
  private final TableRepository tables;

  public DefaultOrderService(
      OrderRepository orders, MenuRepository menus, TableRepository tables) {
    this.orders = Objects.requireNonNull(orders, "orders");
    this.menus = Objects.requireNonNull(menus, "menus");
    this.tables = Objects.requireNonNull(tables, "tables");
  }

  @Override
  public Order openOrder(int tableNo) {
    tables
        .findByNumber(tableNo)
        .orElseThrow(() -> new TableUnavailableException("Table " + tableNo + " does not exist"));
    if (orders.findActiveByTable(tableNo).isPresent()) {
      throw new TableUnavailableException("Table " + tableNo + " already has an active order");
    }
    Order order = new Order(tableNo);
    orders.save(order);
    return order;
  }

  @Override
  public OrderLine addItem(String orderId, String itemId, int qty, String note) {
    Objects.requireNonNull(orderId, "orderId");
    Objects.requireNonNull(itemId, "itemId");
    if (qty <= 0) {
      throw new IllegalArgumentException("qty must be > 0, was " + qty);
    }
    Order order = requireOrder(orderId);
    MenuItem item =
        menus.findItemById(itemId).orElseThrow(() -> new ItemNotFoundException("Item " + itemId));
    OrderLine line = order.addLine(item, qty, note);
    orders.save(order);
    return line;
  }

  @Override
  public void removeLine(String orderId, String lineId) {
    Objects.requireNonNull(orderId, "orderId");
    Objects.requireNonNull(lineId, "lineId");
    Order order = requireOrder(orderId);
    order.removeLine(lineId);
    orders.save(order);
  }

  @Override
  public Optional<Order> getActiveOrder(int tableNo) {
    return orders.findActiveByTable(tableNo);
  }

  @Override
  public void markPaid(String orderId) {
    Objects.requireNonNull(orderId, "orderId");
    Order order = requireOrder(orderId);
    order.markPaid();
    orders.save(order);
    // Table release (status -> AVAILABLE) is Stream C's TableService.release, not here.
  }

  private Order requireOrder(String orderId) {
    return orders.findById(orderId).orElseThrow(() -> new OrderNotFoundException(orderId));
  }
}
