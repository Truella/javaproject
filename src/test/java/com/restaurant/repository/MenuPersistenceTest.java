package com.restaurant.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.restaurant.model.MenuCategory;
import com.restaurant.model.MenuItem;
import com.restaurant.model.Order;
import com.restaurant.model.Reservation;
import com.restaurant.model.Table;
import com.restaurant.model.TableStatus;
import com.restaurant.service.DefaultMenuService;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MenuPersistenceTest {
  @TempDir
  Path tempDirectory;

  @Test
  void menuServiceValidatesCategoriesItemsAndPrices() {
    InMemoryMenuRepository menus = new InMemoryMenuRepository();
    DefaultMenuService service = new DefaultMenuService(menus);

    MenuCategory category = service.addCategory("Drinks");
    MenuItem item = service.addItem(category.getId(), "Cola", new BigDecimal("2.50"));

    assertEquals(category, item.getCategory());
    assertThrows(
        IllegalArgumentException.class,
        () -> service.addCategory(" drinks "));
    assertThrows(
        IllegalArgumentException.class,
        () -> service.addItem(category.getId(), "cola", new BigDecimal("3")));
    assertThrows(
        IllegalArgumentException.class,
        () -> service.addItem(category.getId(), "Water", new BigDecimal("-1")));
  }

  @Test
  void fileMenuRepositoryReloadsCategoryRelationships() {
    FileMenuRepository menus = new FileMenuRepository(tempDirectory);
    MenuCategory drinks = new MenuCategory("Drinks");
    MenuItem cola = new MenuItem("Cola", new BigDecimal("2.50"), drinks);
    drinks.addItem(cola);
    menus.saveCategory(drinks);
    menus.saveItem(cola);

    FileMenuRepository reloaded = new FileMenuRepository(tempDirectory);
    MenuItem loaded = reloaded.findItemById(cola.getId()).orElseThrow();

    assertEquals("Cola", loaded.getName());
    assertNotNull(loaded.getCategory());
    assertEquals("Drinks", loaded.getCategory().getName());
    assertEquals(1, loaded.getCategory().getItems().size());
  }

  @Test
  void fileRepositoriesReloadCoreDataAndSeedData() {
    FileMenuRepository menus = new FileMenuRepository(tempDirectory.resolve("menu"));
    FileTableRepository tables =
        new FileTableRepository(tempDirectory.resolve("tables"));
    FileReservationRepository reservations =
        new FileReservationRepository(tempDirectory.resolve("reservations"));

    SeedDataLoader.load(menus, tables, reservations);

    assertEquals(4, menus.findAllCategories().size());
    assertEquals(10, tables.findAll().size());
    assertEquals(3, reservations.findAll().size());

    FileTableRepository reloadedTables =
        new FileTableRepository(tempDirectory.resolve("tables"));
    FileReservationRepository reloadedReservations =
        new FileReservationRepository(tempDirectory.resolve("reservations"));
    assertEquals(10, reloadedTables.findAll().size());
    assertEquals(3, reloadedReservations.findAll().size());
  }

  @Test
  void fileOrderRepositoryRelinksMenuItems() {
    FileMenuRepository menus = new FileMenuRepository(tempDirectory.resolve("menu-order"));
    MenuCategory drinks = new MenuCategory("Drinks");
    MenuItem cola = new MenuItem("Cola", new BigDecimal("2.50"), drinks);
    drinks.addItem(cola);
    menus.saveCategory(drinks);
    menus.saveItem(cola);

    FileOrderRepository orders =
        new FileOrderRepository(menus, tempDirectory.resolve("orders"));
    Order order = new Order(1);
    order.addLine(cola, 2, "No ice");
    orders.save(order);

    FileOrderRepository reloaded = new FileOrderRepository(
        menus, tempDirectory.resolve("orders"));
    Order loaded = reloaded.findById(order.getId()).orElseThrow();

    assertEquals(1, loaded.getLines().size());
    assertEquals("Cola", loaded.getLines().get(0).getItem().getName());
    assertEquals("Drinks", loaded.getLines().get(0).getItem().getCategory().getName());
  }

  @Test
  void inMemoryRepositoriesSupportAllFourDataTypes() {
    InMemoryMenuRepository menus = new InMemoryMenuRepository();
    InMemoryTableRepository tables = new InMemoryTableRepository();
    InMemoryReservationRepository reservations =
        new InMemoryReservationRepository();
    InMemoryOrderRepository orders = new InMemoryOrderRepository();

    MenuCategory category = new MenuCategory("Drinks");
    MenuItem item = new MenuItem("Cola", new BigDecimal("2.50"), category);
    category.addItem(item);
    menus.saveCategory(category);
    menus.saveItem(item);

    Table table = new Table(1, 4);
    tables.save(table);

    Reservation reservation = new Reservation(
        "Taylor", "555-0100", 3,
        LocalDateTime.now().plusDays(1).withHour(18).withMinute(0).withSecond(0).withNano(0),
        1);
    reservations.save(reservation);

    Order order = new Order(1);
    order.addLine(item, 2, "Cold");
    orders.save(order);

    assertEquals(category, menus.findCategoryById(category.getId()).orElseThrow());
    assertEquals(item, menus.findItemById(item.getId()).orElseThrow());
    assertEquals(TableStatus.AVAILABLE, tables.findByNumber(1).orElseThrow().getStatus());
    assertEquals(
        reservation,
        reservations.findByDate(LocalDate.now().plusDays(1)).get(0));
    assertEquals(order, orders.findActiveByTable(1).orElseThrow());
  }
}
