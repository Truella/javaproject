package com.restaurant.repository;

import com.restaurant.model.Order;
import java.util.List;
import java.util.Optional;

/** Phase 0 contract. Owner: Stream B (impl), Stream A (consumer). */
public interface OrderRepository {
  void save(Order order);

  Optional<Order> findById(String id);

  Optional<Order> findActiveByTable(int tableNumber);

  List<Order> findByTable(int tableNumber);

  List<Order> findAll();
}
