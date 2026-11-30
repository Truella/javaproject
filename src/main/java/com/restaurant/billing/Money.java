package com.restaurant.billing;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Shared money helpers: scale 2, HALF_UP everywhere. */
public final class Money {
  public static final int SCALE = 2;
  public static final RoundingMode ROUNDING = RoundingMode.HALF_UP;
  public static final BigDecimal ZERO = BigDecimal.ZERO.setScale(SCALE, ROUNDING);

  private Money() {}

  /** Rounds to 2dp HALF_UP; null becomes 0.00. Negative results are NOT clamped. */
  public static BigDecimal rounded(BigDecimal value) {
    if (value == null) {
      return ZERO;
    }
    return value.setScale(SCALE, ROUNDING);
  }
}
