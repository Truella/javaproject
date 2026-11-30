package com.restaurant.billing;

import static org.junit.jupiter.api.Assertions.*;

import com.restaurant.model.Bill;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class BillSplitterTest {
  private Bill bill(String total) {
    return new Bill("o1", 1, Map.of("Mains", new BigDecimal(total)), new BigDecimal(total),
        Money.ZERO, Money.ZERO, Money.ZERO, new BigDecimal(total));
  }

  @Test
  void evenSplit() {
    List<BigDecimal> shares = BillSplitter.split(bill("9.00"), 3);
    assertEquals(List.of(new BigDecimal("3.00"), new BigDecimal("3.00"), new BigDecimal("3.00")), shares);
  }

  @Test
  void remainderPenniesGoToEarliestSharesAndSumHolds() {
    List<BigDecimal> shares = BillSplitter.split(bill("10.00"), 3);
    assertEquals(new BigDecimal("3.34"), shares.get(0));
    assertEquals(new BigDecimal("3.33"), shares.get(1));
    assertEquals(new BigDecimal("3.33"), shares.get(2));
    BigDecimal sum = shares.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    assertEquals(new BigDecimal("10.00"), sum);
  }

  @Test
  void invalidPeopleRejected() {
    assertThrows(IllegalArgumentException.class, () -> BillSplitter.split(bill("10.00"), 0));
  }
}
