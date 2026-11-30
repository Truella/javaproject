package com.restaurant.service;

import com.restaurant.model.Table;
import java.time.LocalDateTime;
import java.util.List;

/** Phase 0 contract. Implementation: Stream C. */
public interface TableService {
  List<Table> getAllTables();

  /** Tables free for the slot starting at {@code dateTime} that fit {@code partySize}. */
  List<Table> getAvailableTables(LocalDateTime dateTime, int partySize);

  void seat(int tableNo);

  void release(int tableNo);

  Table addTable(int tableNo, int capacity);

  void removeTable(int tableNo);
}
