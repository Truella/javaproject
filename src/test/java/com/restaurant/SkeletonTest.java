package com.restaurant;

import com.restaurant.model.*;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class SkeletonTest {
  @Test
  void modelsInstantiate() {
    MenuCategory drinks = new MenuCategory("Drinks");
    MenuItem cola = new MenuItem("Cola", new BigDecimal("2.50"), drinks);
    assertNotNull(drinks.getId());
    assertNotNull(cola.getId());
    assertEquals("Drinks", drinks.getName());
    assertEquals(drinks, cola.getCategory());
    Table t = new Table(1, 4);
    assertEquals(TableStatus.AVAILABLE, t.getStatus());
    Order o = new Order(1);
    assertEquals(OrderStatus.OPEN, o.getStatus());
    assertTrue(o.getLines().isEmpty());
  }
}
