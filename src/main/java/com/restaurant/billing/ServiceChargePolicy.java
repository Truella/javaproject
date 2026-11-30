package com.restaurant.billing;

import java.math.BigDecimal;

/** Pluggable service charge. Implementations: Stream A (A3/A4). */
public interface ServiceChargePolicy {
  BigDecimal charge(BigDecimal amount);

  String getDescription();
}
