package com.restaurant.billing;

import static org.junit.jupiter.api.Assertions.*;

import com.restaurant.model.MenuCategory;
import com.restaurant.model.MenuItem;
import com.restaurant.model.Order;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

class CategoryDiscountRuleTest {
  private Order orderWith(MenuItem... items) {
    Order order = new Order(1);
    for (MenuItem item : items) {
      order.addLine(item, 1, "");
    }
    return order;
  }

  @Test
  void appliesOnlyToMatchingCategory() {
    MenuCategory drinks = new MenuCategory("Drinks");
    MenuCategory mains = new MenuCategory("Mains");
    MenuItem cola = new MenuItem("Cola", new BigDecimal("10.00"), drinks);
    MenuItem steak = new MenuItem("Steak", new BigDecimal("20.00"), mains);

    CategoryDiscountRule rule = new CategoryDiscountRule("Drinks", new BigDecimal("0.20"));
    assertEquals(new BigDecimal("2.00"), rule.discount(orderWith(cola, steak)));
  }

  @Test
  void matchingIsCaseInsensitive() {
    MenuCategory drinks = new MenuCategory("drinks");
    MenuItem cola = new MenuItem("Cola", new BigDecimal("10.00"), drinks);
    CategoryDiscountRule rule = new CategoryDiscountRule("DRINKS", new BigDecimal("0.50"));
    assertEquals(new BigDecimal("5.00"), rule.discount(orderWith(cola)));
  }

  @Test
  void noMatchingItemsGivesZero() {
    MenuCategory mains = new MenuCategory("Mains");
    MenuItem steak = new MenuItem("Steak", new BigDecimal("20.00"), mains);
    CategoryDiscountRule rule = new CategoryDiscountRule("Drinks", new BigDecimal("0.20"));
    assertEquals(Money.ZERO, rule.discount(orderWith(steak)));
    assertEquals(Money.ZERO, rule.discount(new Order(1)));
  }

  @Test
  void timeWindowFiltersByOrderCreationTime() {
    MenuCategory drinks = new MenuCategory("Drinks");
    MenuItem cola = new MenuItem("Cola", new BigDecimal("10.00"), drinks);
    Order lunch = new Order("id-1", 1, com.restaurant.model.OrderStatus.OPEN,
        LocalDateTime.of(2026, 5, 1, 12, 0));
    lunch.addLine(cola, 1, "");
    Order evening = new Order("id-2", 1, com.restaurant.model.OrderStatus.OPEN,
        LocalDateTime.of(2026, 5, 1, 20, 0));
    evening.addLine(cola, 1, "");

    CategoryDiscountRule happyHour = new CategoryDiscountRule(
        "Drinks", new BigDecimal("0.20"), LocalTime.of(17, 0), LocalTime.of(19, 0));
    assertEquals(Money.ZERO, happyHour.discount(lunch));
    assertEquals(Money.ZERO, happyHour.discount(evening));

    Order inWindow = new Order("id-3", 1, com.restaurant.model.OrderStatus.OPEN,
        LocalDateTime.of(2026, 5, 1, 18, 0));
    inWindow.addLine(cola, 1, "");
    assertEquals(new BigDecimal("2.00"), happyHour.discount(inWindow));
  }

  @Test
  void overnightWindowWrapsMidnight() {
    MenuCategory drinks = new MenuCategory("Drinks");
    MenuItem cola = new MenuItem("Cola", new BigDecimal("10.00"), drinks);
    CategoryDiscountRule late = new CategoryDiscountRule(
        "Drinks", new BigDecimal("0.10"), LocalTime.of(22, 0), LocalTime.of(2, 0));
    Order night = new Order("n1", 1, com.restaurant.model.OrderStatus.OPEN,
        LocalDateTime.of(2026, 5, 1, 23, 30));
    night.addLine(cola, 1, "");
    assertEquals(new BigDecimal("1.00"), late.discount(night));
  }

  @Test
  void invalidPercentRejected() {
    assertThrows(IllegalArgumentException.class,
        () -> new CategoryDiscountRule("Drinks", new BigDecimal("1.50")));
    assertThrows(IllegalArgumentException.class,
        () -> new CategoryDiscountRule("Drinks", new BigDecimal("-0.10")));
  }
}
