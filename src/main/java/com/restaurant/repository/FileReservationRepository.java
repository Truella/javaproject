package com.restaurant.repository;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.restaurant.model.Reservation;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class FileReservationRepository implements ReservationRepository {
  private final Path file;
  private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
  private final Map<String, Reservation> reservations = new LinkedHashMap<>();

  public FileReservationRepository() {
    this(Path.of("data", "reservations.json"));
  }

  public FileReservationRepository(String directory) {
    this(Path.of(directory, "reservations.json"));
  }

  public FileReservationRepository(Path directoryOrFile) {
    this.file = directoryOrFile.toString().endsWith(".json")
        ? directoryOrFile
        : directoryOrFile.resolve("reservations.json");
    load();
  }

  @Override
  public void save(Reservation reservation) {
    reservations.put(reservation.getId(), reservation);
    write();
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
    write();
  }

  private void load() {
    if (!Files.exists(file)) {
      return;
    }
    try {
      String json = Files.readString(file, StandardCharsets.UTF_8);
      if (json.isBlank()) {
        return;
      }
      Type type = new TypeToken<List<ReservationRecord>>() { }.getType();
      List<ReservationRecord> records = gson.fromJson(json, type);
      if (records == null) {
        return;
      }
      boolean pruned = false;
      for (ReservationRecord record : records) {
        try {
          Reservation reservation = new Reservation(
              record.id,
              record.guestName,
              record.phone,
              record.partySize,
              LocalDateTime.parse(record.dateTime),
              record.tableNumber);
          reservations.put(reservation.getId(), reservation);
        } catch (IllegalArgumentException | NullPointerException expiredOrCorrupt) {
          // Past reservations can no longer be honoured, and corrupt rows cannot
          // be rehydrated — drop them instead of refusing to start at all.
          pruned = true;
        }
      }
      if (pruned) {
        write();
      }
    } catch (IOException | RuntimeException exception) {
      throw new IllegalStateException("Unable to load reservation file " + file, exception);
    }
  }

  private void write() {
    List<ReservationRecord> records = reservations.values().stream()
        .map(reservation -> new ReservationRecord(
            reservation.getId(),
            reservation.getGuestName(),
            reservation.getPhone(),
            reservation.getPartySize(),
            reservation.getDateTime().toString(),
            reservation.getTableNumber()))
        .toList();
    try {
      Files.createDirectories(file.toAbsolutePath().getParent());
      Files.writeString(file, gson.toJson(records), StandardCharsets.UTF_8);
    } catch (IOException exception) {
      throw new IllegalStateException("Unable to save reservation file " + file, exception);
    }
  }

  private static class ReservationRecord {
    final String id;
    final String guestName;
    final String phone;
    final int partySize;
    final String dateTime;
    final int tableNumber;

    ReservationRecord(
        String id,
        String guestName,
        String phone,
        int partySize,
        String dateTime,
        int tableNumber) {
      this.id = id;
      this.guestName = guestName;
      this.phone = phone;
      this.partySize = partySize;
      this.dateTime = dateTime;
      this.tableNumber = tableNumber;
    }
  }
}
