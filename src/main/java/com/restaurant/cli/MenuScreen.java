package com.restaurant.cli;

import com.restaurant.model.MenuCategory;
import com.restaurant.model.MenuItem;
import com.restaurant.service.MenuService;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Menu management screen. Owner: Stream D (D3).
 * Talks to {@link MenuService} only.
 */
public class MenuScreen {
  private final MenuService menus;
  private final InputHelper in;

  public MenuScreen(MenuService menus, InputHelper in) {
    this.menus = menus;
    this.in = in;
  }

  public void run() {
    while (true) {
      System.out.println("\n--- Menu: categories and items ---");
      System.out.println("1. Show the full menu");
      System.out.println("2. Add a category");
      System.out.println("3. Add an item to a category");
      System.out.println("4. Remove an item");
      System.out.println("0. Back to main menu");
      int choice = in.readInt("Choice");
      try {
        switch (choice) {
          case 1 -> printMenu();
          case 2 -> menus.addCategory(in.readString("Category name"));
          case 3 -> addItem();
          case 4 -> removeItem();
          case 0 -> {
            return;
          }
          default -> System.out.println("Unknown choice — enter a number 0-4.");
        }
      } catch (IllegalArgumentException e) {
        System.out.println("Error: " + e.getMessage());
      }
    }
  }

  public void printMenu() {
    List<MenuCategory> categories = new ArrayList<>(menus.getCategories());
    categories.sort(Comparator.comparing(MenuCategory::getName));
    if (categories.isEmpty()) {
      System.out.println("(menu is empty)");
      return;
    }
    for (MenuCategory category : categories) {
      System.out.println("[" + category.getName() + "]");
      List<MenuItem> items = new ArrayList<>(category.getItems());
      items.sort(Comparator.comparing(MenuItem::getName));
      for (int i = 0; i < items.size(); i++) {
        MenuItem item = items.get(i);
        System.out.printf("  %s  %s  %s%n",
            item.getId().substring(0, 8), item.getName(), item.getPrice().toPlainString());
      }
    }
  }

  private void addItem() {
    MenuCategory category = pickCategory();
    if (category == null) {
      return;
    }
    menus.addItem(category.getId(), in.readString("Item name"), in.readMoney("Price"));
    System.out.println("Item added.");
  }

  private void removeItem() {
    List<MenuItem> items = allItemsSorted();
    if (items.isEmpty()) {
      System.out.println("(menu is empty)");
      return;
    }
    listItems(items);
    int pick = in.readInt("Item number (0 to cancel)", 0);
    if (pick == 0) {
      return;
    }
    if (pick > items.size()) {
      System.out.println("Unknown item number.");
      return;
    }
    menus.removeItem(items.get(pick - 1).getId());
    System.out.println("Item removed.");
  }

  /** Numbered category picker, null on cancel. */
  private MenuCategory pickCategory() {
    List<MenuCategory> categories = new ArrayList<>(menus.getCategories());
    categories.sort(Comparator.comparing(MenuCategory::getName));
    if (categories.isEmpty()) {
      System.out.println("(no categories yet)");
      return null;
    }
    for (int i = 0; i < categories.size(); i++) {
      System.out.printf("  %d. %s%n", i + 1, categories.get(i).getName());
    }
    int pick = in.readInt("Category number (0 to cancel)", 0);
    if (pick == 0 || pick > categories.size()) {
      return null;
    }
    return categories.get(pick - 1);
  }

  private List<MenuItem> allItemsSorted() {
    List<MenuItem> items = new ArrayList<>();
    for (MenuCategory category : menus.getCategories()) {
      items.addAll(category.getItems());
    }
    items.sort(Comparator.comparing((MenuItem i) -> i.getCategory().getName())
        .thenComparing(MenuItem::getName));
    return items;
  }

  private void listItems(List<MenuItem> items) {
    for (int i = 0; i < items.size(); i++) {
      MenuItem item = items.get(i);
      System.out.printf("  %d. [%s] %s  %s%n",
          i + 1, item.getCategory().getName(), item.getName(), item.getPrice().toPlainString());
    }
  }
}
