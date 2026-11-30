package com.restaurant.repository;

import com.restaurant.model.Reservation;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Phase 0 contract. Owner: Stream B (impl), Stream C (consumer). */
public interface ReservationRepository {
  void save(Reservation reservation);

  Optional<Reservation> findById(String id);

  List<Reservation> findByDate(LocalDate date);

  List<Reservation> findAll();

  void delete(String id);
}
