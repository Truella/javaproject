package com.restaurant;

import static org.junit.jupiter.api.Assertions.*;

import com.restaurant.billing.CategoryDiscountRule;
import com.restaurant.billing.FlatServiceCharge;
import com.restaurant.billing.PercentageTaxPolicy;
import com.restaurant.model.Bill;
import com.restaurant.model.MenuCategory;
import com.restaurant.model.MenuItem;
import com.restaurant.model.Order;
import com.restaurant.model.Reservation;
import com.restaurant.model.TableStatus;
import com.restaurant.repository.InMemoryMenuRepository;
import com.restaurant.repository.InMemoryOrderRepository;
import com.restaurant.repository.InMemoryReservationRepository;
import com.restaurant.repository.InMemoryTableRepository;
import com.restaurant.service.BillingService;
import com.restaurant.service.DefaultBillingService;
import com.restaurant.service.DefaultMenuService;
import com.restaurant.service.DefaultOrderService;
import com.restaurant.service.DefaultReservationService;
import com.restaurant.service.DefaultTableService;
import com.restaurant.service.MenuService;
import com.restaurant.service.OrderService;
import com.restaurant.service.ReservationService;
import com.restaurant.service.TableService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Stream D (D7): full flow against the real services with in-memory repositories:
 * reserve, seat, order across 3 categories, bill with a discount, pay, release.
 */
class EndToEndFlowTest {
  private MenuService menus;
  private TableService tables;
  private ReservationService reservations;
  private OrderService orders;
  private BillingService billing;

  @BeforeEach
  void setUp() {
    InMemoryMenuRepository menuRepo = new InMemoryMenuRepository();
    InMemoryTableRepository tableRepo = new InMemoryTableRepository();
    InMemoryReservationRepository reservationRepo = new InMemoryReservationRepository();
    InMemoryOrderRepository orderRepo = new InMemoryOrderRepository();
    menus = new DefaultMenuService(menuRepo);
    tables = new DefaultTableService(tableRepo, reservationRepo);
    reservations = new DefaultReservationService(reservationRepo, tableRepo);
    orders = new DefaultOrderService(orderRepo, menuRepo, tableRepo);
    billing = new DefaultBillingService(
        orderRepo,
        List.of(new CategoryDiscountRule("Drinks", new BigDecimal("0.20"))),
        new PercentageTaxPolicy(new BigDecimal("0.10")),
        new FlatServiceCharge(new BigDecimal("2.00")));
    tables.addTable(1, 4);
  }

  @Test
  void reserveSeatOrderBillPayRelease() {
    MenuCategory starters = menus.addCategory("Starters");
    MenuCategory mains = menus.addCategory("Mains");
    MenuCategory drinks = menus.addCategory("Drinks");
    MenuItem soup = menus.addItem(starters.getId(), "Soup", new BigDecimal("5.00"));
    MenuItem steak = menus.addItem(mains.getId(), "Steak", new BigDecimal("20.00"));
    MenuItem cola = menus.addItem(drinks.getId(), "Cola", new BigDecimal("2.50"));

    LocalDateTime when = LocalDateTime.now().plusDays(1).withHour(19).withMinute(0)
        .withSecond(0).withNano(0);
    Reservation reservation = reservations.reserve("Guest", "555-0000", 2, when, 1);
    assertNotNull(reservation.getId());

    tables.seat(1);
    assertEquals(TableStatus.OCCUPIED,
        tables.getAllTables().stream().filter(t -> t.getTableNumber() == 1)
            .findFirst().orElseThrow().getStatus());

    Order order = orders.openOrder(1);
    orders.addItem(order.getId(), soup.getId(), 1, "");
    orders.addItem(order.getId(), steak.getId(), 1, "");
    orders.addItem(order.getId(), cola.getId(), 2, "");

    Bill bill = billing.generateBill(order.getId());
    assertEquals(3, bill.getSubtotalByCategory().size());
    assertTrue(bill.getDiscountTotal().compareTo(BigDecimal.ZERO) > 0);
    assertEquals(new BigDecimal("30.00"), bill.getSubtotal());
    assertEquals(new BigDecimal("1.00"), bill.getDiscountTotal());

    orders.markPaid(order.getId());
    assertTrue(orders.getActiveOrder(1).isEmpty());

    // The future reservation keeps the table RESERVED on release by design,
    // so cancel it first to complete the pay-and-release flow.
    reservations.cancel(reservation.getId());
    tables.release(1);
    assertEquals(TableStatus.AVAILABLE,
        tables.getAllTables().stream().filter(t -> t.getTableNumber() == 1)
            .findFirst().orElseThrow().getStatus());
  }
}
