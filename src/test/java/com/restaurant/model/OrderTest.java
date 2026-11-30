package com.restaurant.model;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OrderTest {
  private MenuCategory drinks;
  private MenuCategory mains;
  private MenuItem cola;
  private MenuItem steak;

  @BeforeEach
  void setUp() {
    drinks = new MenuCategory("Drinks");
    mains = new MenuCategory("Mains");
    cola = new MenuItem("Cola", new BigDecimal("2.50"), drinks);
    steak = new MenuItem("Steak", new BigDecimal("18.00"), mains);
  }

  @Test
  void addLineMergesSameItemAndNote() {
    Order order = new Order(1);
    OrderLine first = order.addLine(cola, 1, "");
    OrderLine second = order.addLine(cola, 2, "");
    assertSame(first, second);
    assertEquals(1, order.getLines().size());
    assertEquals(3, first.getQuantity());
  }

  @Test
  void differentNotesDoNotMerge() {
    Order order = new Order(1);
    order.addLine(cola, 1, "no ice");
    order.addLine(cola, 1, "extra ice");
    assertEquals(2, order.getLines().size());
  }

  @Test
  void nullNoteNormalisesToEmptyAndMerges() {
    Order order = new Order(1);
    order.addLine(cola, 1, null);
    order.addLine(cola, 1, "");
    assertEquals(1, order.getLines().size());
    assertEquals("", order.getLines().get(0).getNote());
  }

  @Test
  void addLineRejectsBadQuantity() {
    Order order = new Order(1);
    assertThrows(IllegalArgumentException.class, () -> order.addLine(cola, 0, ""));
    assertThrows(IllegalArgumentException.class, () -> order.addLine(cola, -2, ""));
  }

  @Test
  void removeLineUnknownIdThrows() {
    Order order = new Order(1);
    order.addLine(cola, 1, "");
    assertThrows(IllegalArgumentException.class, () -> order.removeLine("nope"));
  }

  @Test
  void changeQuantitySetsRemovesAndRejectsNegative() {
    Order order = new Order(1);
    OrderLine line = order.addLine(cola, 2, "");
    order.changeQuantity(line.getId(), 5);
    assertEquals(5, line.getQuantity());
    order.changeQuantity(line.getId(), 0);
    assertTrue(order.getLines().isEmpty());
    OrderLine other = order.addLine(steak, 1, "");
    assertThrows(IllegalArgumentException.class, () -> order.changeQuantity(other.getId(), -1));
    assertThrows(IllegalArgumentException.class, () -> order.changeQuantity("ghost", 1));
  }

  @Test
  void orderLineQuantityAlwaysPositive() {
    assertThrows(IllegalArgumentException.class, () -> new OrderLine(cola, 0, ""));
    OrderLine line = new OrderLine(cola, 1, "");
    assertThrows(IllegalArgumentException.class, () -> line.setQuantity(0));
  }

  @Test
  void statusTransitions() {
    Order order = new Order(1);
    order.markServed();
    assertEquals(OrderStatus.SERVED, order.getStatus());
    order.markPaid();
    assertEquals(OrderStatus.PAID, order.getStatus());
    assertThrows(IllegalStateException.class, order::markPaid);
    assertThrows(IllegalStateException.class, order::markServed);
  }

  @Test
  void openToPaidFastPathAllowed() {
    Order order = new Order(1);
    order.markPaid();
    assertEquals(OrderStatus.PAID, order.getStatus());
  }

  @Test
  void lockedOrderRejectsMutation() {
    Order order = new Order(1);
    order.addLine(cola, 1, "");
    order.markServed();
    assertThrows(IllegalStateException.class, () -> order.addLine(steak, 1, ""));
    assertThrows(
        IllegalStateException.class, () -> order.removeLine(order.getLines().get(0).getId()));
  }
}
