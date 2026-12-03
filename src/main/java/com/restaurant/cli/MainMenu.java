package com.restaurant.cli;

import com.restaurant.service.BillingService;
import com.restaurant.service.MenuService;
import com.restaurant.service.OrderService;
import com.restaurant.service.ReservationService;
import com.restaurant.service.TableService;

/**
 * Top-level console navigation. Owner: Stream D (D2/D3).
 * Talks to service interfaces only — no repositories, no files, no model mutation.
 */
public class MainMenu {
  private final InputHelper in;
  private final MenuScreen menuScreen;
  private final TableScreen tableScreen;
  private final ReservationScreen reservationScreen;
  private final OrderScreen orderScreen;
  private final BillingScreen billingScreen;

  public MainMenu(
      InputHelper in,
      MenuService menus,
      TableService tables,
      ReservationService reservations,
      OrderService orders,
      BillingService billing) {
    this.in = in;
    this.menuScreen = new MenuScreen(menus, in);
    this.tableScreen = new TableScreen(tables, in);
    this.reservationScreen = new ReservationScreen(reservations, tables, in);
    this.orderScreen = new OrderScreen(orders, menus, in);
    this.billingScreen = new BillingScreen(orders, billing, tables, in);
  }

  /** Kept for Phase 0 compatibility; prefer the full constructor above. */
  public MainMenu() {
    this.in = null;
    this.menuScreen = null;
    this.tableScreen = null;
    this.reservationScreen = null;
    this.orderScreen = null;
    this.billingScreen = null;
  }

  /** Prints the Phase 0 placeholder. Real loop lands in D2/D3. */
  public void run() {
    if (in == null) {
      System.out.println("Restaurant system — Phase 0 skeleton. CLI lands in Stream D.");
      return;
    }
    runLoop();
  }

  private void runLoop() {
    System.out.println("Welcome to the Restaurant Reservation & Ordering System.");
    while (true) {
      System.out.println("\n=== Main menu ===");
      System.out.println("1. Menu");
      System.out.println("2. Tables");
      System.out.println("3. Reservations");
      System.out.println("4. Orders");
      System.out.println("5. Billing");
      System.out.println("0. Exit");
      try {
        int choice = in.readInt("Choice");
        switch (choice) {
          case 1 -> menuScreen.run();
          case 2 -> tableScreen.run();
          case 3 -> reservationScreen.run();
          case 4 -> orderScreen.run();
          case 5 -> billingScreen.run();
          case 0 -> {
            System.out.println("Goodbye.");
            return;
          }
          default -> System.out.println("Unknown choice.");
        }
      } catch (InputHelper.EndOfInputException e) {
        System.out.println("\nGoodbye.");
        return;
      } catch (IllegalArgumentException | IllegalStateException e) {
        System.out.println("Error: " + e.getMessage());
      }
    }
  }
}
