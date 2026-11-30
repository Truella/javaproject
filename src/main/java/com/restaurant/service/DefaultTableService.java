package com.restaurant.service;

import com.restaurant.exception.TableUnavailableException;
import com.restaurant.model.Reservation;
import com.restaurant.model.Table;
import com.restaurant.model.TableStatus;
import com.restaurant.repository.ReservationRepository;
import com.restaurant.repository.TableRepository;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** Repository-backed table management and seating. */
public class DefaultTableService implements TableService {
  private final TableRepository tables;
  private final ReservationRepository reservations;

  public DefaultTableService(TableRepository tables, ReservationRepository reservations) {
    this.tables = Objects.requireNonNull(tables, "tables");
    this.reservations = Objects.requireNonNull(reservations, "reservations");
  }

  @Override
  public List<Table> getAllTables() {
    return tables.findAll().stream().sorted(Comparator.comparingInt(Table::getTableNumber)).toList();
  }

  @Override
  public List<Table> getAvailableTables(LocalDateTime dateTime, int partySize) {
    Objects.requireNonNull(dateTime, "dateTime");
    if (partySize <= 0) {
      throw new IllegalArgumentException("Party size must be positive");
    }
    return tables.findAll().stream()
        .filter(table -> table.getStatus() != TableStatus.OCCUPIED)
        .filter(table -> table.canAccommodate(partySize))
        .filter(table -> !hasConflict(table.getTableNumber(), dateTime))
        .sorted(Comparator.comparingInt(Table::getCapacity).thenComparingInt(Table::getTableNumber))
        .toList();
  }

  @Override
  public void seat(int tableNo) {
    Table table = requireTable(tableNo);
    if (table.getStatus() == TableStatus.OCCUPIED) {
      throw new TableUnavailableException("Table " + tableNo + " is already occupied");
    }
    table.seat();
    tables.save(table);
  }

  @Override
  public void release(int tableNo) {
    Table table = requireTable(tableNo);
    if (table.getStatus() != TableStatus.OCCUPIED) {
      throw new TableUnavailableException("Table " + tableNo + " is not occupied");
    }
    table.release();
    // Preserve a reserved status when a later booking still exists.
    if (reservations.findAll().stream()
        .anyMatch(r -> r.getTableNumber() == tableNo
            && r.getDateTime().isAfter(LocalDateTime.now()))) {
      table.reserve();
    }
    tables.save(table);
  }

  @Override
  public Table addTable(int tableNo, int capacity) {
    if (tableNo <= 0 || capacity <= 0) {
      throw new IllegalArgumentException("Table number and capacity must be positive");
    }
    if (tables.findByNumber(tableNo).isPresent()) {
      throw new IllegalArgumentException("Table " + tableNo + " already exists");
    }
    Table table = new Table(tableNo, capacity);
    tables.save(table);
    return table;
  }

  @Override
  public void removeTable(int tableNo) {
    Table table = requireTable(tableNo);
    if (table.getStatus() != TableStatus.AVAILABLE
        || reservations.findAll().stream().anyMatch(r -> r.getTableNumber() == tableNo)) {
      throw new TableUnavailableException("Cannot remove table " + tableNo + " while it is in use or reserved");
    }
    tables.delete(tableNo);
  }

  private Table requireTable(int tableNo) {
    return tables.findByNumber(tableNo)
        .orElseThrow(() -> new TableUnavailableException("Table " + tableNo + " does not exist"));
  }

  private boolean hasConflict(int tableNo, LocalDateTime dateTime) {
    return reservations.findAll().stream()
        .filter(reservation -> reservation.getTableNumber() == tableNo)
        .anyMatch(reservation ->
            reservation.overlaps(dateTime, DefaultReservationService.SLOT_DURATION));
  }
}
