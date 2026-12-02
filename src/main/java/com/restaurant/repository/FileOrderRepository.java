package com.restaurant.repository;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.restaurant.model.MenuItem;
import com.restaurant.model.Order;
import com.restaurant.model.OrderStatus;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class FileOrderRepository implements OrderRepository {
  private final Path file;
  private final MenuRepository menus;
  private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
  private final Map<String, Order> orders = new LinkedHashMap<>();

  public FileOrderRepository(MenuRepository menus) {
    this(menus, Path.of("data", "orders.json"));
  }

  public FileOrderRepository(MenuRepository menus, String directory) {
    this(menus, Path.of(directory, "orders.json"));
  }

  public FileOrderRepository(MenuRepository menus, Path directoryOrFile) {
    if (menus == null) {
      throw new IllegalArgumentException("menus must not be null");
    }
    this.menus = menus;
    this.file = directoryOrFile.toString().endsWith(".json")
        ? directoryOrFile
        : directoryOrFile.resolve("orders.json");
    load();
  }

  @Override
  public void save(Order order) {
    orders.put(order.getId(), order);
    write();
  }

  @Override
  public Optional<Order> findById(String id) {
    return Optional.ofNullable(orders.get(id));
  }

  @Override
  public Optional<Order> findActiveByTable(int tableNumber) {
    return orders.values().stream()
        .filter(order -> order.getTableNumber() == tableNumber)
        .filter(order -> order.getStatus() != OrderStatus.PAID)
        .findFirst();
  }

  @Override
  public List<Order> findByTable(int tableNumber) {
    return orders.values().stream()
        .filter(order -> order.getTableNumber() == tableNumber)
        .toList();
  }

  @Override
  public List<Order> findAll() {
    return List.copyOf(orders.values());
  }

  private void load() {
    if (!Files.exists(file)) {
      return;
    }
    try {
      String json = Files.readString(file, StandardCharsets.UTF_8);
      if (json.isBlank()) {
        return;
      }
      Type type = new TypeToken<List<OrderRecord>>() { }.getType();
      List<OrderRecord> records = gson.fromJson(json, type);
      if (records == null) {
        return;
      }
      for (OrderRecord record : records) {
        Order order = new Order(
            record.id,
            record.tableNumber,
            OrderStatus.OPEN,
            LocalDateTime.parse(record.createdAt));
        for (LineRecord lineRecord : record.lines) {
          MenuItem item = menus.findItemById(lineRecord.itemId)
              .orElseThrow(() -> new IllegalStateException(
                  "Cannot relink order " + record.id + ": menu item "
                      + lineRecord.itemId + " is missing"));
          order.addLine(item, lineRecord.quantity, lineRecord.note);
        }
        order.setStatus(record.status);
        orders.put(order.getId(), order);
      }
    } catch (IOException | RuntimeException exception) {
      throw new IllegalStateException("Unable to load order file " + file, exception);
    }
  }

  private void write() {
    List<OrderRecord> records = orders.values().stream()
        .map(order -> new OrderRecord(
            order.getId(),
            order.getTableNumber(),
            order.getStatus(),
            order.getCreatedAt().toString(),
            order.getLines().stream()
                .map(line -> new LineRecord(
                    line.getId(),
                    line.getItem().getId(),
                    line.getQuantity(),
                    line.getNote()))
                .toList()))
        .toList();
    try {
      Files.createDirectories(file.toAbsolutePath().getParent());
      Files.writeString(file, gson.toJson(records), StandardCharsets.UTF_8);
    } catch (IOException exception) {
      throw new IllegalStateException("Unable to save order file " + file, exception);
    }
  }

  private static class OrderRecord {
    final String id;
    final int tableNumber;
    final OrderStatus status;
    final String createdAt;
    final List<LineRecord> lines;

    OrderRecord(
        String id,
        int tableNumber,
        OrderStatus status,
        String createdAt,
        List<LineRecord> lines) {
      this.id = id;
      this.tableNumber = tableNumber;
      this.status = status;
      this.createdAt = createdAt;
      this.lines = lines;
    }
  }

  private static class LineRecord {
    final String id;
    final String itemId;
    final int quantity;
    final String note;

    LineRecord(String id, String itemId, int quantity, String note) {
      this.id = id;
      this.itemId = itemId;
      this.quantity = quantity;
      this.note = note;
    }
  }
}
