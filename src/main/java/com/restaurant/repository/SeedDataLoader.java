package com.restaurant.repository;

import com.restaurant.model.MenuCategory;
import com.restaurant.model.MenuItem;
import com.restaurant.model.Reservation;
import com.restaurant.model.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class SeedDataLoader {
  private SeedDataLoader() {
  }

  public static void load(
      MenuRepository menus,
      TableRepository tables,
      ReservationRepository reservations) {
    if (menus == null || tables == null || reservations == null) {
      throw new IllegalArgumentException("repositories must not be null");
    }

    if (menus.findAllCategories().isEmpty()) {
      loadMenu(menus);
    }
    if (tables.findAll().isEmpty()) {
      for (int number = 1; number <= 10; number++) {
        tables.save(new Table(number, number <= 4 ? 2 : number <= 8 ? 4 : 6));
      }
    }
    if (reservations.findAll().isEmpty()) {
      LocalDateTime first = LocalDateTime.now().plusDays(1).withMinute(0).withSecond(0).withNano(0);
      Reservation firstReservation =
          new Reservation("Alex Morgan", "555-0101", 2, first.plusHours(18), 1);
      Reservation secondReservation =
          new Reservation("Sam Lee", "555-0102", 4, first.plusHours(19), 4);
      Reservation thirdReservation =
          new Reservation("Jordan Kim", "555-0103", 6, first.plusDays(1).plusHours(18), 8);
      reservations.save(firstReservation);
      reservations.save(secondReservation);
      reservations.save(thirdReservation);
      for (int tableNumber : List.of(1, 4, 8)) {
        Table table = tables.findByNumber(tableNumber).orElseThrow();
        table.reserve();
        tables.save(table);
      }
    }
  }

  private static void loadMenu(MenuRepository menus) {
    MenuCategory starters = menusCategory(menus, "Starters");
    MenuCategory mains = menusCategory(menus, "Mains");
    MenuCategory drinks = menusCategory(menus, "Drinks");
    MenuCategory desserts = menusCategory(menus, "Desserts");

    addItem(menus, starters, "Garlic Bread", "4.50");
    addItem(menus, starters, "Soup of the Day", "5.50");
    addItem(menus, starters, "Chicken Wings", "7.50");
    addItem(menus, mains, "Grilled Chicken", "12.50");
    addItem(menus, mains, "Beef Burger", "13.50");
    addItem(menus, drinks, "Orange Juice", "3.50");
    addItem(menus, drinks, "Iced Tea", "3.00");
    addItem(menus, drinks, "Mineral Water", "2.50");
    addItem(menus, desserts, "Chocolate Cake", "6.00");
    addItem(menus, desserts, "Fruit Salad", "5.00");
  }

  private static MenuCategory menusCategory(MenuRepository menus, String name) {
    MenuCategory category = new MenuCategory(name);
    menus.saveCategory(category);
    return category;
  }

  private static void addItem(
      MenuRepository menus,
      MenuCategory category,
      String name,
      String price) {
    MenuItem item = new MenuItem(name, new BigDecimal(price), category);
    category.addItem(item);
    menus.saveItem(item);
  }
}
