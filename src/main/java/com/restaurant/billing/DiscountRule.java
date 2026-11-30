package com.restaurant.billing;

import com.restaurant.model.Order;
import java.math.BigDecimal;

/** Pluggable discount. Implementations: Stream A (A3/A4). */
public interface DiscountRule {
  /** Amount to subtract from the order's subtotal (>= 0). */
  BigDecimal discount(Order order);

  /** Human-readable label for the bill, e.g. "Drinks 20% off". */
  String getDescription();
}
