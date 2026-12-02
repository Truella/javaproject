package com.restaurant.repository;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.restaurant.model.Table;
import com.restaurant.model.TableStatus;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class FileTableRepository implements TableRepository {
  private final Path file;
  private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
  private final Map<Integer, Table> tables = new LinkedHashMap<>();

  public FileTableRepository() {
    this(Path.of("data", "tables.json"));
  }

  public FileTableRepository(String directory) {
    this(Path.of(directory, "tables.json"));
  }

  public FileTableRepository(Path directoryOrFile) {
    this.file = directoryOrFile.toString().endsWith(".json")
        ? directoryOrFile
        : directoryOrFile.resolve("tables.json");
    load();
  }

  @Override
  public void save(Table table) {
    tables.put(table.getTableNumber(), table);
    write();
  }

  @Override
  public Optional<Table> findByNumber(int tableNumber) {
    return Optional.ofNullable(tables.get(tableNumber));
  }

  @Override
  public List<Table> findAll() {
    return List.copyOf(tables.values());
  }

  @Override
  public void delete(int tableNumber) {
    tables.remove(tableNumber);
    write();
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
      Type type = new TypeToken<List<TableRecord>>() { }.getType();
      List<TableRecord> records = gson.fromJson(json, type);
      if (records == null) {
        return;
      }
      for (TableRecord record : records) {
        Table table = new Table(record.tableNumber, record.capacity, record.status);
        tables.put(table.getTableNumber(), table);
      }
    } catch (IOException | RuntimeException exception) {
      throw new IllegalStateException("Unable to load table file " + file, exception);
    }
  }

  private void write() {
    List<TableRecord> records = tables.values().stream()
        .map(table -> new TableRecord(
            table.getTableNumber(), table.getCapacity(), table.getStatus()))
        .toList();
    try {
      Files.createDirectories(file.toAbsolutePath().getParent());
      Files.writeString(file, gson.toJson(records), StandardCharsets.UTF_8);
    } catch (IOException exception) {
      throw new IllegalStateException("Unable to save table file " + file, exception);
    }
  }

  private static class TableRecord {
    final int tableNumber;
    final int capacity;
    final TableStatus status;

    TableRecord(int tableNumber, int capacity, TableStatus status) {
      this.tableNumber = tableNumber;
      this.capacity = capacity;
      this.status = status;
    }
  }
}
