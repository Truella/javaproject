package com.restaurant.billing;

import java.math.BigDecimal;
import java.util.Objects;

/** Tax as a fraction of the taxable amount, e.g. 0.10 = 10%. */
public class PercentageTaxPolicy implements TaxPolicy {
  private final BigDecimal rate;

  public PercentageTaxPolicy(BigDecimal rate) {
    this.rate = Objects.requireNonNull(rate, "rate");
    if (rate.compareTo(BigDecimal.ZERO) < 0 || rate.compareTo(BigDecimal.ONE) > 0) {
      throw new IllegalArgumentException("tax rate must be in [0,1], was " + rate);
    }
  }

  @Override
  public BigDecimal tax(BigDecimal taxableAmount) {
    Objects.requireNonNull(taxableAmount, "taxableAmount");
    if (taxableAmount.compareTo(BigDecimal.ZERO) <= 0) {
      return Money.ZERO;
    }
    return Money.rounded(taxableAmount.multiply(rate));
  }

  @Override
  public String getDescription() {
    return "Tax " + rate.multiply(new BigDecimal("100")).stripTrailingZeros().toPlainString() + "%";
  }

  public BigDecimal getRate() {
    return rate;
  }
}
