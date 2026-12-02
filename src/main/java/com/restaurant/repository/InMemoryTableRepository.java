package com.restaurant.repository;

import com.restaurant.model.Table;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryTableRepository implements TableRepository {
  private final Map<Integer, Table> tables = new LinkedHashMap<>();

  @Override
  public void save(Table table) {
    if (table == null) {
      throw new IllegalArgumentException("table must not be null");
    }
    tables.put(table.getTableNumber(), table);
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
  }
}
