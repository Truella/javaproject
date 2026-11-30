package com.restaurant.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class TableReservationModelTest {
  @Test
  void tableValidatesCapacityAndPartySize() {
    assertThrows(IllegalArgumentException.class, () -> new Table(1, 0));
    Table table = new Table(1, 4);
    assertTrue(table.canAccommodate(4));
    assertFalse(table.canAccommodate(5));
    assertThrows(IllegalArgumentException.class, () -> table.canAccommodate(0));
    assertThrows(IllegalArgumentException.class, () -> table.setCapacity(-1));
  }

  @Test
  void tableEnforcesLegalStatusTransitions() {
    Table table = new Table(1, 4);
    table.reserve();
    table.seat();
    table.release();

    assertEquals(TableStatus.AVAILABLE, table.getStatus());
    table.seat();
    assertThrows(IllegalStateException.class, table::reserve);
  }

  @Test
  void reservationValidatesFieldsAndFutureDate() {
    LocalDateTime future = LocalDateTime.now().plusDays(1);
    assertThrows(
        IllegalArgumentException.class,
        () -> new Reservation("Guest", "123", 0, future, 1));
    assertThrows(
        IllegalArgumentException.class,
        () -> new Reservation("Guest", "123", 2, LocalDateTime.now().minusMinutes(1), 1));
    assertThrows(
        IllegalArgumentException.class,
        () -> new Reservation(" ", "123", 2, future, 1));
  }

  @Test
  void reservationIntervalsUseHalfOpenOverlapRules() {
    LocalDateTime start = LocalDateTime.now().plusDays(1);
    Reservation reservation = new Reservation("Guest", "123", 2, start, 1);
    Duration slot = Duration.ofMinutes(90);

    assertTrue(reservation.overlaps(start.plusMinutes(89), slot));
    assertFalse(reservation.overlaps(start.plusMinutes(90), slot));
  }
}
