package com.restaurant.service;

import static org.junit.jupiter.api.Assertions.*;

import com.restaurant.exception.ItemNotFoundException;
import com.restaurant.exception.OrderNotFoundException;
import com.restaurant.exception.TableUnavailableException;
import com.restaurant.model.MenuCategory;
import com.restaurant.model.MenuItem;
import com.restaurant.model.Order;
import com.restaurant.model.OrderStatus;
import com.restaurant.model.Table;
import com.restaurant.model.TableStatus;
import com.restaurant.repository.MenuRepository;
import com.restaurant.repository.OrderRepository;
import com.restaurant.repository.TableRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** A2/A6: one active order per table, history, service validation. Fakes live in test only. */
class DefaultOrderServiceTest {
  private FakeOrders orders;
  private FakeMenus menus;
  private FakeTables tables;
  private DefaultOrderService svc;
  private MenuItem cola;

  @BeforeEach
  void setUp() {
    orders = new FakeOrders();
    menus = new FakeMenus();
    tables = new FakeTables();
    svc = new DefaultOrderService(orders, menus, tables);
    tables.save(new Table(1, 4, TableStatus.AVAILABLE));
    MenuCategory drinks = new MenuCategory("Drinks");
    menus.saveCategory(drinks);
    cola = new MenuItem("Cola", new BigDecimal("2.50"), drinks);
    menus.saveItem(cola);
  }

  @Test
  void openOrderAndBlockSecondActiveOrder() {
    Order first = svc.openOrder(1);
    assertEquals(1, first.getTableNumber());
    assertEquals(OrderStatus.OPEN, first.getStatus());
    assertThrows(TableUnavailableException.class, () -> svc.openOrder(1));
  }

  @Test
  void openOrderUnknownTableThrows() {
    assertThrows(TableUnavailableException.class, () -> svc.openOrder(99));
  }

  @Test
  void paidOrderFreesTableForNewOrderAndHistoryKept() {
    Order first = svc.openOrder(1);
    svc.markPaid(first.getId());
    Order second = svc.openOrder(1); // must succeed: only one *active* (non-PAID) order
    assertNotEquals(first.getId(), second.getId());
    assertEquals(2, orders.findByTable(1).size());
  }

  @Test
  void addItemMergesAndValidates() {
    Order order = svc.openOrder(1);
    var line1 = svc.addItem(order.getId(), cola.getId(), 1, "");
    var line2 = svc.addItem(order.getId(), cola.getId(), 2, "");
    assertSame(line1.getId(), line2.getId());
    assertEquals(3, line1.getQuantity());
    assertThrows(IllegalArgumentException.class,
        () -> svc.addItem(order.getId(), cola.getId(), 0, ""));
    assertThrows(ItemNotFoundException.class,
        () -> svc.addItem(order.getId(), "ghost-item", 1, ""));
    assertThrows(OrderNotFoundException.class, () -> svc.addItem("ghost-order", cola.getId(), 1, ""));
  }

  @Test
  void addItemOnLockedOrderThrows() {
    Order order = svc.openOrder(1);
    svc.markPaid(order.getId());
    assertThrows(IllegalStateException.class,
        () -> svc.addItem(order.getId(), cola.getId(), 1, ""));
  }

  @Test
  void removeLineAndUnknownLine() {
    Order order = svc.openOrder(1);
    var line = svc.addItem(order.getId(), cola.getId(), 1, "");
    svc.removeLine(order.getId(), line.getId());
    assertTrue(svc.getActiveOrder(1).orElseThrow().getLines().isEmpty());
    assertThrows(IllegalArgumentException.class, () -> svc.removeLine(order.getId(), line.getId()));
  }

  @Test
  void markPaidTwiceThrows() {
    Order order = svc.openOrder(1);
    svc.markPaid(order.getId());
    assertEquals(OrderStatus.PAID, orders.findById(order.getId()).orElseThrow().getStatus());
    assertThrows(IllegalStateException.class, () -> svc.markPaid(order.getId()));
  }

  @Test
  void getActiveOrderEmptyWhenNone() {
    assertTrue(svc.getActiveOrder(1).isEmpty());
  }

  // --- test-local fakes (production impls are Stream B's) ---
  static class FakeOrders implements OrderRepository {
    final Map<String, Order> store = new HashMap<>();

    @Override
    public void save(Order order) {
      store.put(order.getId(), order);
    }

    @Override
    public Optional<Order> findById(String id) {
      return Optional.ofNullable(store.get(id));
    }

    @Override
    public Optional<Order> findActiveByTable(int tableNumber) {
      return store.values().stream()
          .filter(o -> o.getTableNumber() == tableNumber && o.getStatus() != OrderStatus.PAID)
          .findFirst();
    }

    @Override
    public List<Order> findByTable(int tableNumber) {
      List<Order> out = new ArrayList<>();
      for (Order o : store.values()) {
        if (o.getTableNumber() == tableNumber) {
          out.add(o);
        }
      }
      return out;
    }

    @Override
    public List<Order> findAll() {
      return new ArrayList<>(store.values());
    }
  }

  static class FakeMenus implements MenuRepository {
    final Map<String, MenuCategory> cats = new HashMap<>();
    final Map<String, MenuItem> items = new HashMap<>();

    @Override
    public void saveCategory(MenuCategory category) {
      cats.put(category.getId(), category);
    }

    @Override
    public Optional<MenuCategory> findCategoryById(String id) {
      return Optional.ofNullable(cats.get(id));
    }

    @Override
    public List<MenuCategory> findAllCategories() {
      return new ArrayList<>(cats.values());
    }

    @Override
    public void deleteCategory(String id) {
      cats.remove(id);
    }

    @Override
    public void saveItem(MenuItem item) {
      items.put(item.getId(), item);
    }

    @Override
    public Optional<MenuItem> findItemById(String id) {
      return Optional.ofNullable(items.get(id));
    }

    @Override
    public void deleteItem(String id) {
      items.remove(id);
    }
  }

  static class FakeTables implements TableRepository {
    final Map<Integer, Table> store = new HashMap<>();

    @Override
    public void save(Table table) {
      store.put(table.getTableNumber(), table);
    }

    @Override
    public Optional<Table> findByNumber(int tableNumber) {
      return Optional.ofNullable(store.get(tableNumber));
    }

    @Override
    public List<Table> findAll() {
      return new ArrayList<>(store.values());
    }

    @Override
    public void delete(int tableNumber) {
      store.remove(tableNumber);
    }
  }
}
