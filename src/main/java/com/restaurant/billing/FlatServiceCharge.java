package com.restaurant.billing;

import java.math.BigDecimal;
import java.util.Objects;

/** Fixed service charge per bill, e.g. 2.00. Zero when the amount is zero or negative. */
public class FlatServiceCharge implements ServiceChargePolicy {
  private final BigDecimal amount;

  public FlatServiceCharge(BigDecimal amount) {
    this.amount = Objects.requireNonNull(amount, "amount");
    if (amount.compareTo(BigDecimal.ZERO) < 0) {
      throw new IllegalArgumentException("service charge must be >= 0, was " + amount);
    }
  }

  @Override
  public BigDecimal charge(BigDecimal amount) {
    Objects.requireNonNull(amount, "amount");
    if (amount.compareTo(BigDecimal.ZERO) <= 0) {
      return Money.ZERO;
    }
    return Money.rounded(this.amount);
  }

  @Override
  public String getDescription() {
    return "Service charge " + Money.rounded(amount).toPlainString();
  }

  public BigDecimal getAmount() {
    return Money.rounded(amount);
  }
}
