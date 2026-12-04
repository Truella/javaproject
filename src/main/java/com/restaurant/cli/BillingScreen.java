package com.restaurant.cli;

import com.restaurant.billing.BillSplitter;
import com.restaurant.model.Bill;
import com.restaurant.model.Order;
import com.restaurant.service.BillingService;
import com.restaurant.service.OrderService;
import com.restaurant.service.TableService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Billing screen. Owner: Stream D (D3/D5).
 * Talks to {@link BillingService}, {@link OrderService} and {@link TableService} only.
 */
public class BillingScreen {
  private final OrderService orders;
  private final BillingService billing;
  private final TableService tables;
  private final InputHelper in;

  public BillingScreen(
      OrderService orders, BillingService billing, TableService tables, InputHelper in) {
    this.orders = orders;
    this.billing = billing;
    this.tables = tables;
    this.in = in;
  }

  public void run() {
    while (true) {
      System.out.println("\n--- Billing: computed live from the order, never stored ---");
      System.out.println("1. Show the bill for a table");
      System.out.println("2. Preview an even split between N people");
      System.out.println("3. Take payment and free the table");
      System.out.println("0. Back to main menu");
      int choice = in.readInt("Choice");
      try {
        switch (choice) {
          case 1 -> showBill();
          case 2 -> splitPreview();
          case 3 -> payAndRelease();
          case 0 -> {
            return;
          }
          default -> System.out.println("Unknown choice — enter a number 0-3.");
        }
      } catch (IllegalArgumentException | IllegalStateException e) {
        System.out.println("Error: " + e.getMessage());
      }
    }
  }

  private Optional<Order> activeOrder() {
    int tableNo = in.readInt("Table number", 1);
    Optional<Order> active = orders.getActiveOrder(tableNo);
    if (active.isEmpty()) {
      System.out.println("(no open order on table " + tableNo
          + " — open one under Orders first)");
    }
    return active;
  }

  private void showBill() {
    Optional<Order> active = activeOrder();
    if (active.isEmpty()) {
      return;
    }
    Bill bill = billing.generateBill(active.get().getId());
    System.out.println();
    System.out.print(BillPrinter.format(active.get(), bill));
  }

  private void splitPreview() {
    Optional<Order> active = activeOrder();
    if (active.isEmpty()) {
      return;
    }
    int people = in.readInt("Split between how many people", 1);
    Bill bill = billing.generateBill(active.get().getId());
    List<BigDecimal> shares = BillSplitter.split(bill, people);
    System.out.println("Each share:");
    for (int i = 0; i < shares.size(); i++) {
      System.out.printf("  Person %d: %s%n", i + 1, shares.get(i).toPlainString());
    }
  }

  private void payAndRelease() {
    Optional<Order> active = activeOrder();
    if (active.isEmpty()) {
      return;
    }
    Order order = active.get();
    Bill bill = billing.generateBill(order.getId());
    System.out.print(BillPrinter.format(order, bill));
    if (!in.confirm("Confirm payment of " + bill.getGrandTotal().toPlainString())) {
      System.out.println("Payment cancelled.");
      return;
    }
    orders.markPaid(order.getId());
    try {
      tables.release(order.getTableNumber());
      System.out.println("Paid. Table " + order.getTableNumber() + " is free.");
    } catch (IllegalArgumentException | IllegalStateException e) {
      System.out.println("Paid. Note: table could not be released: " + e.getMessage());
    }
  }
}
