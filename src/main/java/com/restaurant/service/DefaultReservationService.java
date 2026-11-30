package com.restaurant.service;

import com.restaurant.exception.ReservationConflictException;
import com.restaurant.model.Reservation;
import com.restaurant.model.Table;
import com.restaurant.model.TableStatus;
import com.restaurant.repository.ReservationRepository;
import com.restaurant.repository.TableRepository;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** Repository-backed reservation operations using fixed 90-minute booking slots. */
public class DefaultReservationService implements ReservationService {
  public static final Duration SLOT_DURATION = Duration.ofMinutes(90);

  private final ReservationRepository reservations;
  private final TableRepository tables;

  public DefaultReservationService(
      ReservationRepository reservations, TableRepository tables) {
    this.reservations = Objects.requireNonNull(reservations, "reservations");
    this.tables = Objects.requireNonNull(tables, "tables");
  }

  @Override
  public Reservation reserve(
      String guestName, String phone, int partySize, LocalDateTime dateTime, int tableNo) {
    Reservation candidate = new Reservation(guestName, phone, partySize, dateTime, tableNo);
    Table table =
        tables.findByNumber(tableNo)
            .orElseThrow(() -> new IllegalArgumentException("Table " + tableNo + " does not exist"));
    if (!table.canAccommodate(partySize)) {
      throw new IllegalArgumentException("Table " + tableNo + " cannot fit party of " + partySize);
    }
    boolean conflict =
        reservations.findAll().stream()
            .filter(existing -> existing.getTableNumber() == tableNo)
            .anyMatch(existing -> existing.overlaps(dateTime, SLOT_DURATION));
    if (conflict) {
      throw new ReservationConflictException(
          "Table " + tableNo + " is already reserved during that time slot");
    }
    reservations.save(candidate);
    if (table.getStatus() == TableStatus.AVAILABLE) {
      table.reserve();
      tables.save(table);
    }
    return candidate;
  }

  @Override
  public void cancel(String id) {
    Objects.requireNonNull(id, "id");
    Reservation reservation =
        reservations.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Reservation " + id + " does not exist"));
    reservations.delete(id);
    tables.findByNumber(reservation.getTableNumber()).ifPresent(table -> {
      if (table.getStatus() == TableStatus.RESERVED
          && reservations.findAll().stream()
              .noneMatch(r -> r.getTableNumber() == table.getTableNumber())) {
        table.release();
        tables.save(table);
      }
    });
  }

  @Override
  public List<Reservation> listByDate(LocalDate date) {
    Objects.requireNonNull(date, "date");
    return reservations.findByDate(date).stream()
        .sorted(Comparator.comparing(Reservation::getDateTime))
        .toList();
  }
}
