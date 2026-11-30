package com.restaurant.billing;

import com.restaurant.model.Bill;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Stream A stretch (A8): split a bill's grand total evenly across N people, to the penny. */
public final class BillSplitter {
  private BillSplitter() {}

  /**
   * Splits {@code bill.getGrandTotal()} into {@code people} shares. The remainder pennies
   * go to the earliest shares, so shares always sum exactly to the grand total.
   */
  public static List<BigDecimal> split(Bill bill, int people) {
    Objects.requireNonNull(bill, "bill");
    if (people <= 0) {
      throw new IllegalArgumentException("people must be > 0, was " + people);
    }
    long totalCents = Money.rounded(bill.getGrandTotal()).movePointRight(2).longValueExact();
    long each = totalCents / people;
    long remainder = totalCents % people;
    List<BigDecimal> shares = new ArrayList<>(people);
    for (int i = 0; i < people; i++) {
      long cents = each + (i < remainder ? 1 : 0);
      shares.add(Money.rounded(BigDecimal.valueOf(cents).movePointLeft(2)));
    }
    return List.copyOf(shares);
  }
}
