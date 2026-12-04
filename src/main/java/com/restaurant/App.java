package com.restaurant;

import com.restaurant.billing.CategoryDiscountRule;
import com.restaurant.billing.FlatServiceCharge;
import com.restaurant.billing.PercentageTaxPolicy;
import com.restaurant.cli.InputHelper;
import com.restaurant.cli.MainMenu;
import com.restaurant.repository.FileMenuRepository;
import com.restaurant.repository.FileOrderRepository;
import com.restaurant.repository.FileReservationRepository;
import com.restaurant.repository.FileTableRepository;
import com.restaurant.repository.MenuRepository;
import com.restaurant.repository.OrderRepository;
import com.restaurant.repository.ReservationRepository;
import com.restaurant.repository.SeedDataLoader;
import com.restaurant.repository.TableRepository;
import com.restaurant.service.BillingService;
import com.restaurant.service.DefaultBillingService;
import com.restaurant.service.DefaultMenuService;
import com.restaurant.service.DefaultOrderService;
import com.restaurant.service.DefaultReservationService;
import com.restaurant.service.DefaultTableService;
import com.restaurant.ui.UiLauncher;
import java.math.BigDecimal;
import java.util.List;
import java.util.Scanner;

/**
 * Entry point + manual DI wiring. Owner: Stream D (D4).
 * File-backed repositories persist under {@code data/}; seed data loads on
 * first run when the stores are empty.
 */
public class App {
  public static void main(String[] args) {
    MenuRepository menus = new FileMenuRepository();
    TableRepository tables = new FileTableRepository();
    ReservationRepository reservations = new FileReservationRepository();
    OrderRepository orders = new FileOrderRepository(menus);

    SeedDataLoader.load(menus, tables, reservations);

    BillingService billing = new DefaultBillingService(
        orders,
        List.of(new CategoryDiscountRule("Drinks", new BigDecimal("0.20"))),
        new PercentageTaxPolicy(new BigDecimal("0.10")),
        new FlatServiceCharge(new BigDecimal("2.00")));

    InputHelper input = new InputHelper(new Scanner(System.in));
    var menuService = new DefaultMenuService(menus);
    var tableService = new DefaultTableService(tables, reservations);
    var reservationService = new DefaultReservationService(reservations, tables);
    var orderService = new DefaultOrderService(orders, menus, tables);
    for (String arg : args) {
      if (arg.equalsIgnoreCase("--ui") || arg.equalsIgnoreCase("ui")
          || arg.equalsIgnoreCase("--gui") || arg.equalsIgnoreCase("gui")) {
        UiLauncher.launch(
            menuService, tableService, reservationService, orderService, billing);
        return;
      }
    }
    new MainMenu(input, menuService, tableService, reservationService, orderService, billing)
        .run();
  }
}
