package com.restaurant.repository;

import com.restaurant.model.Order;
import com.restaurant.model.OrderStatus;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryOrderRepository implements OrderRepository {
  private final Map<String, Order> orders = new LinkedHashMap<>();

  @Override
  public void save(Order order) {
    if (order == null) {
      throw new IllegalArgumentException("order must not be null");
    }
    orders.put(order.getId(), order);
  }

  @Override
  public Optional<Order> findById(String id) {
    return Optional.ofNullable(orders.get(id));
  }

  @Override
  public Optional<Order> findActiveByTable(int tableNumber) {
    return orders.values().stream()
        .filter(order -> order.getTableNumber() == tableNumber)
        .filter(order -> order.getStatus() != OrderStatus.PAID)
        .findFirst();
  }

  @Override
  public List<Order> findByTable(int tableNumber) {
    return orders.values().stream()
        .filter(order -> order.getTableNumber() == tableNumber)
        .toList();
  }

  @Override
  public List<Order> findAll() {
    return List.copyOf(orders.values());
  }
}
