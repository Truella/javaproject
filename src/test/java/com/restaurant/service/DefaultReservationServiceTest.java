package com.restaurant.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.restaurant.exception.ReservationConflictException;
import com.restaurant.model.Reservation;
import com.restaurant.model.Table;
import com.restaurant.model.TableStatus;
import com.restaurant.repository.ReservationRepository;
import com.restaurant.repository.TableRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DefaultReservationServiceTest {
  private FakeReservations reservations;
  private FakeTables tables;
  private DefaultReservationService reservationService;
  private DefaultTableService tableService;
  private LocalDateTime bookingTime;

  @BeforeEach
  void setUp() {
    reservations = new FakeReservations();
    tables = new FakeTables();
    reservationService = new DefaultReservationService(reservations, tables);
    tableService = new DefaultTableService(tables, reservations);
    bookingTime = LocalDateTime.now().plusDays(2).withSecond(0).withNano(0);
    tables.save(new Table(1, 2));
    tables.save(new Table(2, 4));
    tables.save(new Table(3, 6));
  }

  @Test
  void rejectsOverlappingReservationOnSameTable() {
    reservationService.reserve("A", "111", 2, bookingTime, 1);

    assertThrows(
        ReservationConflictException.class,
        () -> reservationService.reserve("B", "222", 2, bookingTime.plusMinutes(45), 1));
  }

  @Test
  void allowsAdjacentSlotsAndReservationsOnDifferentTables() {
    reservationService.reserve("A", "111", 2, bookingTime, 1);

    Reservation adjacent =
        reservationService.reserve("B", "222", 2, bookingTime.plusMinutes(90), 1);
    Reservation otherTable =
        reservationService.reserve("C", "333", 2, bookingTime.plusMinutes(30), 2);

    assertEquals(1, adjacent.getTableNumber());
    assertEquals(2, otherTable.getTableNumber());
  }

  @Test
  void rejectsReservationWhenPartyExceedsTableCapacity() {
    assertThrows(
        IllegalArgumentException.class,
        () -> reservationService.reserve("A", "111", 3, bookingTime, 1));
  }

  @Test
  void availabilityFiltersConflictsAndOrdersByBestFit() {
    reservationService.reserve("A", "111", 2, bookingTime, 2);

    List<Table> available = tableService.getAvailableTables(bookingTime, 2);

    assertEquals(List.of(1, 3), available.stream().map(Table::getTableNumber).toList());
    assertEquals(2, available.get(0).getCapacity());
  }

  @Test
  void cancellationFreesTheSlotAndTable() {
    Reservation reservation = reservationService.reserve("A", "111", 2, bookingTime, 1);
    assertEquals(TableStatus.RESERVED, tables.findByNumber(1).orElseThrow().getStatus());

    reservationService.cancel(reservation.getId());

    assertTrue(reservations.findById(reservation.getId()).isEmpty());
    assertEquals(TableStatus.AVAILABLE, tables.findByNumber(1).orElseThrow().getStatus());
    assertEquals(3, tableService.getAvailableTables(bookingTime, 2).size());
  }

  @Test
  void listingByDateIsChronological() {
    reservationService.reserve("Later", "111", 2, bookingTime.plusHours(3), 1);
    reservationService.reserve("Earlier", "222", 2, bookingTime, 2);

    List<Reservation> listed = reservationService.listByDate(bookingTime.toLocalDate());

    assertEquals("Earlier", listed.get(0).getGuestName());
    assertEquals("Later", listed.get(1).getGuestName());
  }

  @Test
  void seatingAndReleaseRestoreAvailability() {
    tableService.seat(1);
    assertEquals(TableStatus.OCCUPIED, tables.findByNumber(1).orElseThrow().getStatus());

    tableService.release(1);
    assertEquals(TableStatus.AVAILABLE, tables.findByNumber(1).orElseThrow().getStatus());
  }

  static class FakeReservations implements ReservationRepository {
    private final Map<String, Reservation> store = new HashMap<>();

    @Override
    public void save(Reservation reservation) {
      store.put(reservation.getId(), reservation);
    }

    @Override
    public Optional<Reservation> findById(String id) {
      return Optional.ofNullable(store.get(id));
    }

    @Override
    public List<Reservation> findByDate(LocalDate date) {
      return store.values().stream()
          .filter(reservation -> reservation.getDateTime().toLocalDate().equals(date))
          .toList();
    }

    @Override
    public List<Reservation> findAll() {
      return new ArrayList<>(store.values());
    }

    @Override
    public void delete(String id) {
      store.remove(id);
    }
  }

  static class FakeTables implements TableRepository {
    private final Map<Integer, Table> store = new HashMap<>();

    @Override
    public void save(Table table) {
      store.put(table.getTableNumber(), table);
    }

    @Override
    public Optional<Table> findByNumber(int tableNumber) {
      return Optional.ofNullable(store.get(tableNumber));
    }

    @Override
    public List<Table> findAll() {
      return new ArrayList<>(store.values());
    }

    @Override
    public void delete(int tableNumber) {
      store.remove(tableNumber);
    }
  }
}
