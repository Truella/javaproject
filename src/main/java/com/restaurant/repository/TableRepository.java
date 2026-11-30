package com.restaurant.repository;

import com.restaurant.model.Table;
import java.util.List;
import java.util.Optional;

/** Phase 0 contract. Owner: Stream B (impl), Stream C (consumer). */
public interface TableRepository {
  void save(Table table);

  Optional<Table> findByNumber(int tableNumber);

  List<Table> findAll();

  void delete(int tableNumber);
}
