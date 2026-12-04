package com.restaurant.cli;

import com.restaurant.model.MenuCategory;
import com.restaurant.model.MenuItem;
import com.restaurant.model.Order;
import com.restaurant.model.OrderLine;
import com.restaurant.service.MenuService;
import com.restaurant.service.OrderService;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Ordering screen. Owner: Stream D (D3).
 * Talks to {@link OrderService} and {@link MenuService} only.
 * Note: the service contract has no change-quantity operation, so changing a
 * quantity here is remove-line + add-line with the same note.
 */
public class OrderScreen {
  private final OrderService orders;
  private final MenuService menus;
  private final InputHelper in;

  public OrderScreen(OrderService orders, MenuService menus, InputHelper in) {
    this.orders = orders;
    this.menus = menus;
    this.in = in;
  }

  public void run() {
    while (true) {
      System.out.println("\n--- Orders: one open order per table ---");
      System.out.println("1. Open an order for a table (seat the table first)");
      System.out.println("2. Show the active order on a table");
      System.out.println("3. Add an item to the order");
      System.out.println("4. Remove a line from the order");
      System.out.println("5. Change a line's quantity");
      System.out.println("0. Back to main menu");
      int choice = in.readInt("Choice");
      try {
        switch (choice) {
          case 1 -> openOrder();
          case 2 -> showActive();
          case 3 -> addItem();
          case 4 -> removeLine();
          case 5 -> changeQuantity();
          case 0 -> {
            return;
          }
          default -> System.out.println("Unknown choice — enter a number 0-5.");
        }
      } catch (IllegalArgumentException | IllegalStateException e) {
        System.out.println("Error: " + e.getMessage());
      }
    }
  }

  private void openOrder() {
    int tableNo = in.readInt("Table number", 1);
    Order order = orders.openOrder(tableNo);
    System.out.println("Order " + order.getId().substring(0, 8)
        + " opened for table " + tableNo + ".");
  }

  private void showActive() {
    Optional<Order> active = activeOrder();
    if (active.isPresent()) {
      printOrder(active.get());
    }
  }

  private void addItem() {
    Optional<Order> active = activeOrder();
    if (active.isEmpty()) {
      return;
    }
    MenuItem item = pickItem();
    if (item == null) {
      return;
    }
    int qty = in.readInt("Quantity", 1);
    String note = in.readOptionalString("Note (optional)");
    OrderLine line = orders.addItem(active.get().getId(), item.getId(), qty, note);
    System.out.println("Added " + line.getQuantity() + " x " + item.getName() + ".");
  }

  private void removeLine() {
    Optional<Order> active = activeOrder();
    if (active.isEmpty()) {
      return;
    }
    OrderLine line = pickLine(active.get());
    if (line == null) {
      return;
    }
    orders.removeLine(active.get().getId(), line.getId());
    System.out.println("Line removed.");
  }

  private void changeQuantity() {
    Optional<Order> active = activeOrder();
    if (active.isEmpty()) {
      return;
    }
    OrderLine line = pickLine(active.get());
    if (line == null) {
      return;
    }
    int qty = in.readInt("New quantity (0 removes the line)", 0);
    if (qty == 0) {
      orders.removeLine(active.get().getId(), line.getId());
      System.out.println("Line removed.");
      return;
    }
    orders.removeLine(active.get().getId(), line.getId());
    orders.addItem(active.get().getId(), line.getItem().getId(), qty, line.getNote());
    System.out.println("Quantity updated.");
  }

  private Optional<Order> activeOrder() {
    int tableNo = in.readInt("Table number", 1);
    Optional<Order> active = orders.getActiveOrder(tableNo);
    if (active.isEmpty()) {
      System.out.println("(no open order on table " + tableNo
          + " — use option 1 to open one, after seating the table)");
    }
    return active;
  }

  public void printOrder(Order order) {
    System.out.println("Order " + order.getId().substring(0, 8)
        + "  table " + order.getTableNumber() + "  " + order.getStatus());
    if (order.getLines().isEmpty()) {
      System.out.println("(no lines yet)");
      return;
    }
    for (int i = 0; i < order.getLines().size(); i++) {
      OrderLine line = order.getLines().get(i);
      System.out.printf("  %d. %s  x%d  %s%s%n", i + 1,
          line.getItem().getName(), line.getQuantity(),
          line.getItem().getPrice().toPlainString(),
          line.getNote().isBlank() ? "" : "  (" + line.getNote().trim() + ")");
    }
  }

  private OrderLine pickLine(Order order) {
    if (order.getLines().isEmpty()) {
      System.out.println("(order has no lines)");
      return null;
    }
    printOrder(order);
    int pick = in.readInt("Line number (0 to cancel)", 0);
    if (pick == 0 || pick > order.getLines().size()) {
      return null;
    }
    return order.getLines().get(pick - 1);
  }

  private MenuItem pickItem() {
    List<MenuCategory> categories = new ArrayList<>(menus.getCategories());
    categories.sort(Comparator.comparing(MenuCategory::getName));
    if (categories.isEmpty()) {
      System.out.println("(menu is empty)");
      return null;
    }
    for (int i = 0; i < categories.size(); i++) {
      System.out.printf("  %d. %s%n", i + 1, categories.get(i).getName());
    }
    int cat = in.readInt("Category number (0 to cancel)", 0);
    if (cat == 0 || cat > categories.size()) {
      return null;
    }
    List<MenuItem> items = new ArrayList<>(categories.get(cat - 1).getItems());
    items.sort(Comparator.comparing(MenuItem::getName));
    if (items.isEmpty()) {
      System.out.println("(category is empty)");
      return null;
    }
    for (int i = 0; i < items.size(); i++) {
      System.out.printf("  %d. %s  %s%n",
          i + 1, items.get(i).getName(), items.get(i).getPrice().toPlainString());
    }
    int pick = in.readInt("Item number (0 to cancel)", 0);
    if (pick == 0 || pick > items.size()) {
      return null;
    }
    return items.get(pick - 1);
  }
}
