package com.restaurant.service;

import com.restaurant.model.Reservation;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Phase 0 contract. Implementation: Stream C. */
public interface ReservationService {
  Reservation reserve(
      String guestName, String phone, int partySize, LocalDateTime dateTime, int tableNo);

  void cancel(String id);

  List<Reservation> listByDate(LocalDate date);
}
