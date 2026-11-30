package com.restaurant.service;

import com.restaurant.model.Order;
import com.restaurant.model.OrderLine;
import java.util.Optional;

/** Phase 0 contract. Implementation: Stream A. */
public interface OrderService {
  Order openOrder(int tableNo);

  OrderLine addItem(String orderId, String itemId, int qty, String note);

  void removeLine(String orderId, String lineId);

  Optional<Order> getActiveOrder(int tableNo);

  void markPaid(String orderId);
}
