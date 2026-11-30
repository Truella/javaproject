package com.restaurant.billing;

import java.math.BigDecimal;

/** Pluggable tax. Implementations: Stream A (A3/A4). */
public interface TaxPolicy {
  /** Tax on the given taxable amount (>= 0). */
  BigDecimal tax(BigDecimal taxableAmount);

  String getDescription();
}
