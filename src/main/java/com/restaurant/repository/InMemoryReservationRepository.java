package com.restaurant.repository;

import com.restaurant.model.Reservation;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryReservationRepository implements ReservationRepository {
  private final Map<String, Reservation> reservations = new LinkedHashMap<>();

  @Override
  public void save(Reservation reservation) {
    if (reservation == null) {
      throw new IllegalArgumentException("reservation must not be null");
    }
    reservations.put(reservation.getId(), reservation);
  }

  @Override
  public Optional<Reservation> findById(String id) {
    return Optional.ofNullable(reservations.get(id));
  }

  @Override
  public List<Reservation> findByDate(LocalDate date) {
    return reservations.values().stream()
        .filter(reservation -> reservation.getDateTime().toLocalDate().equals(date))
        .toList();
  }

  @Override
  public List<Reservation> findAll() {
    return List.copyOf(reservations.values());
  }

  @Override
  public void delete(String id) {
    reservations.remove(id);
  }
}
