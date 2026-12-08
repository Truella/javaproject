package com.restaurant.api;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Stream D (live API): reservation statuses live here, not in the Java domain
 * model (Stream C owns {@code model/Reservation}, which has no status field).
 * The Java repositories stay the source of truth for bookings; this store only
 * overlays the two-sided flow state ({@code PENDING} → … → {@code COMPLETED},
 * plus {@code CANCELLED}/{@code NO_SHOW}) and keeps snapshots of closed
 * bookings whose repository records were deleted on cancel.
 */
public final class BookingMetaStore {
  private final Path file;
  private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
  private final Map<String, String> statuses = new LinkedHashMap<>();
  private final Map<String, ClosedBooking> closed = new LinkedHashMap<>();

  public BookingMetaStore() {
    this(Path.of("data", "booking-status.json"));
  }

  public BookingMetaStore(Path file) {
    this.file = file;
    load();
  }

  /** Status for a live booking; bookings unknown here count as CONFIRMED. */
  public synchronized String statusOf(String id) {
    return statuses.getOrDefault(id, "CONFIRMED");
  }

  public synchronized void setStatus(String id, String status) {
    statuses.put(id, status);
    closed.remove(id);
    save();
  }

  /** Remember a booking whose repository record is being deleted. */
  public synchronized void snapshotClosed(
      String id, String guestName, String phone, int partySize, String dateTime,
      int tableNumber, String status) {
    closed.put(id, new ClosedBooking(id, guestName, phone, partySize, dateTime, tableNumber, status));
    statuses.remove(id);
    save();
  }

  public synchronized Map<String, ClosedBooking> closedSnapshot() {
    return Map.copyOf(closed);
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
      Type type = new TypeToken<Persisted>() { }.getType();
      Persisted data = gson.fromJson(json, type);
      if (data != null) {
        if (data.statuses != null) {
          statuses.putAll(data.statuses);
        }
        if (data.closed != null) {
          for (ClosedBooking b : data.closed) {
            closed.put(b.id(), b);
          }
        }
      }
    } catch (IOException | RuntimeException e) {
      System.err.println("BookingMetaStore: starting empty (" + e.getMessage() + ")");
    }
  }

  private void save() {
    try {
      if (file.getParent() != null) {
        Files.createDirectories(file.getParent());
      }
      gson.toJson(new Persisted(statuses, closed.values().stream().toList()), Files.newBufferedWriter(file, StandardCharsets.UTF_8));
    } catch (IOException e) {
      System.err.println("BookingMetaStore: save failed (" + e.getMessage() + ")");
    }
  }

  public record ClosedBooking(
      String id, String guestName, String phone, int partySize, String dateTime,
      int tableNumber, String status) { }

  private record Persisted(Map<String, String> statuses, java.util.List<ClosedBooking> closed) { }
}
