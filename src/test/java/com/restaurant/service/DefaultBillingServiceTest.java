package com.restaurant.service;

import static org.junit.jupiter.api.Assertions.*;

import com.restaurant.billing.CategoryDiscountRule;
import com.restaurant.billing.FlatServiceCharge;
import com.restaurant.billing.Money;
import com.restaurant.billing.PercentageTaxPolicy;
import com.restaurant.exception.OrderNotFoundException;
import com.restaurant.model.Bill;
import com.restaurant.model.MenuCategory;
import com.restaurant.model.MenuItem;
import com.restaurant.model.Order;
import com.restaurant.model.OrderStatus;
import com.restaurant.repository.OrderRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** A7: bill totals, rounding, stacking, empty order. Uses a test-local fake repo (Stream B owns real ones). */
class DefaultBillingServiceTest {
  private MenuCategory drinks;
  private MenuCategory mains;
  private MenuItem cola;
  private MenuItem steak;
  private FakeOrders orders;

  @BeforeEach
  void setUp() {
    drinks = new MenuCategory("Drinks");
    mains = new MenuCategory("Mains");
    cola = new MenuItem("Cola", new BigDecimal("2.50"), drinks);
    steak = new MenuItem("Steak", new BigDecimal("18.00"), mains);
    orders = new FakeOrders();
  }

  private DefaultBillingService service(Order order, List<com.restaurant.billing.DiscountRule> rules) {
    orders.save(order);
    return new DefaultBillingService(
        orders, rules, new PercentageTaxPolicy(new BigDecimal("0.10")),
        new FlatServiceCharge(new BigDecimal("2.00")));
  }

  @Test
  void emptyOrderBillsZeroWithNoTaxOrCharge() {
    DefaultBillingService svc = service(new Order(1), List.of());
    Bill bill = svc.generateBill(orders.lastId);
    assertEquals(Money.ZERO, bill.getSubtotal());
    assertEquals(Money.ZERO, bill.getDiscountTotal());
    assertEquals(Money.ZERO, bill.getTaxTotal());
    assertEquals(Money.ZERO, bill.getServiceCharge());
    assertEquals(Money.ZERO, bill.getGrandTotal());
    assertTrue(bill.getSubtotalByCategory().isEmpty());
  }

  @Test
  void totalsAndCategoryBreakdown() {
    Order order = new Order(5);
    order.addLine(cola, 2, ""); // 5.00 Drinks
    order.addLine(steak, 1, ""); // 18.00 Mains
    DefaultBillingService svc = service(order, List.of());
    Bill bill = svc.generateBill(order.getId());
    assertEquals(new BigDecimal("23.00"), bill.getSubtotal());
    assertEquals(new BigDecimal("5.00"), bill.getSubtotalByCategory().get("Drinks"));
    assertEquals(new BigDecimal("18.00"), bill.getSubtotalByCategory().get("Mains"));
    assertEquals(new BigDecimal("2.30"), bill.getTaxTotal()); // 10% of 23.00
    assertEquals(new BigDecimal("2.00"), bill.getServiceCharge());
    assertEquals(new BigDecimal("27.30"), bill.getGrandTotal());
    assertEquals(5, bill.getTableNumber());
  }

  @Test
  void discountReducesTaxableBase() {
    Order order = new Order(1);
    order.addLine(cola, 4, ""); // 10.00 Drinks
    order.addLine(steak, 1, ""); // 18.00 Mains
    var drinksOff = new CategoryDiscountRule("Drinks", new BigDecimal("0.20")); // -2.00
    DefaultBillingService svc = service(order, List.of(drinksOff));
    Bill bill = svc.generateBill(order.getId());
    assertEquals(new BigDecimal("28.00"), bill.getSubtotal());
    assertEquals(new BigDecimal("2.00"), bill.getDiscountTotal());
    assertEquals(new BigDecimal("2.60"), bill.getTaxTotal()); // 10% of 26.00
    assertEquals(new BigDecimal("30.60"), bill.getGrandTotal()); // 26 + 2.60 + 2.00
  }

  @Test
  void discountsStackAndCapAtSubtotal() {
    Order order = new Order(1);
    order.addLine(cola, 1, ""); // 2.50
    var half = new CategoryDiscountRule("Drinks", new BigDecimal("0.50")); // 1.25
    var quarter = new CategoryDiscountRule("Drinks", new BigDecimal("0.25")); // 0.63 (rounded)
    DefaultBillingService svc = service(order, List.of(half, quarter));
    Bill bill = svc.generateBill(order.getId());
    assertEquals(new BigDecimal("1.88"), bill.getDiscountTotal());

    var everything = new CategoryDiscountRule("Drinks", new BigDecimal("1.00"));
    DefaultBillingService capped = service(order, List.of(everything, everything));
    Bill cappedBill = capped.generateBill(order.getId());
    assertEquals(new BigDecimal("2.50"), cappedBill.getDiscountTotal());
    assertEquals(Money.ZERO, cappedBill.getGrandTotal());
  }

  @Test
  void roundingHalfUp() {
    MenuCategory misc = new MenuCategory("Misc");
    MenuItem fiddly = new MenuItem("Fiddly", new BigDecimal("1.005"), misc);
    Order order = new Order(1);
    order.addLine(fiddly, 1, "");
    DefaultBillingService svc =
        new DefaultBillingService(ordersWith(order), List.of(),
            new PercentageTaxPolicy(new BigDecimal("0.10")),
            new FlatServiceCharge(BigDecimal.ZERO));
    Bill bill = svc.generateBill(order.getId());
    assertEquals(new BigDecimal("1.01"), bill.getSubtotal()); // 1.005 -> 1.01
    assertEquals(new BigDecimal("0.10"), bill.getTaxTotal()); // 10% of 1.01 = 0.101 -> 0.10
    assertEquals(new BigDecimal("1.11"), bill.getGrandTotal());
  }

  @Test
  void unknownOrderThrows() {
    DefaultBillingService svc =
        new DefaultBillingService(orders, List.of(),
            new PercentageTaxPolicy(BigDecimal.ZERO), new FlatServiceCharge(BigDecimal.ZERO));
    assertThrows(OrderNotFoundException.class, () -> svc.generateBill("ghost"));
  }

  // --- test-local fake (Stream B owns production repository impls) ---
  static class FakeOrders implements OrderRepository {
    final Map<String, Order> store = new HashMap<>();
    String lastId;

    void saveAndTrack(Order o) {
      save(o);
      lastId = o.getId();
    }

    @Override
    public void save(Order order) {
      store.put(order.getId(), order);
      lastId = order.getId();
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

  private OrderRepository ordersWith(Order order) {
    FakeOrders f = new FakeOrders();
    f.save(order);
    orders = f;
    return f;
  }
}
