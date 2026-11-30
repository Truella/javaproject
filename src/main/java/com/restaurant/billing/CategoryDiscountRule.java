package com.restaurant.billing;

import com.restaurant.model.Order;
import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.Objects;

/**
 * Percentage discount on one category, e.g. "Drinks 20% off".
 * Matches by category <em>name</em> (case-insensitive). An optional time window
 * restricts the rule to orders created between {@code from} and {@code to}
 * (inclusive, local time) — e.g. happy hour. Null window means always applicable.
 */
public class CategoryDiscountRule implements DiscountRule {
  private final String categoryName;
  private final BigDecimal percent;
  private final LocalTime from;
  private final LocalTime to;

  public CategoryDiscountRule(String categoryName, BigDecimal percent) {
    this(categoryName, percent, null, null);
  }

  public CategoryDiscountRule(String categoryName, BigDecimal percent, LocalTime from, LocalTime to) {
    this.categoryName = Objects.requireNonNull(categoryName, "categoryName");
    if (categoryName.isBlank()) {
      throw new IllegalArgumentException("categoryName must not be blank");
    }
    this.percent = Objects.requireNonNull(percent, "percent");
    if (percent.compareTo(BigDecimal.ZERO) < 0 || percent.compareTo(BigDecimal.ONE) > 0) {
      throw new IllegalArgumentException("percent must be in [0,1], was " + percent);
    }
    if ((from == null) != (to == null)) {
      throw new IllegalArgumentException("from and to must both be set or both be null");
    }
    this.from = from;
    this.to = to;
  }

  @Override
  public BigDecimal discount(Order order) {
    Objects.requireNonNull(order, "order");
    if (!isInWindow(order)) {
      return Money.ZERO;
    }
    BigDecimal base = BigDecimal.ZERO;
    for (var line : order.getLines()) {
      if (line.getItem().getCategory().getName().equalsIgnoreCase(categoryName)) {
        base = base.add(line.getItem().getPrice().multiply(BigDecimal.valueOf(line.getQuantity())));
      }
    }
    if (base.compareTo(BigDecimal.ZERO) <= 0) {
      return Money.ZERO;
    }
    return Money.rounded(base.multiply(percent));
  }

  private boolean isInWindow(Order order) {
    if (from == null) {
      return true;
    }
    LocalTime t = order.getCreatedAt().toLocalTime();
    if (from.compareTo(to) <= 0) {
      return !t.isBefore(from) && !t.isAfter(to); // e.g. 17:00-19:00
    }
    return !t.isBefore(from) || !t.isAfter(to); // overnight, e.g. 22:00-02:00
  }

  @Override
  public String getDescription() {
    String pct = percent.multiply(new BigDecimal("100")).stripTrailingZeros().toPlainString() + "%";
    String base = categoryName + " " + pct + " off";
    return from == null ? base : base + " (" + from + "-" + to + ")";
  }

  public String getCategoryName() {
    return categoryName;
  }

  public BigDecimal getPercent() {
    return percent;
  }
}
