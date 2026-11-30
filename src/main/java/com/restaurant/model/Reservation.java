package com.restaurant.model;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/** A reservation of one table for one time slot. */
public class Reservation {
  private final String id;
  private String guestName;
  private String phone;
  private int partySize;
  private LocalDateTime dateTime;
  private int tableNumber;

  public Reservation(
      String guestName, String phone, int partySize, LocalDateTime dateTime, int tableNumber) {
    this(UUID.randomUUID().toString(), guestName, phone, partySize, dateTime, tableNumber);
  }

  public Reservation(
      String id,
      String guestName,
      String phone,
      int partySize,
      LocalDateTime dateTime,
      int tableNumber) {
    this.id = requireText(id, "id");
    this.guestName = requireText(guestName, "guestName");
    this.phone = requireText(phone, "phone");
    setPartySize(partySize);
    setDateTime(dateTime);
    if (tableNumber <= 0) {
      throw new IllegalArgumentException("Table number must be positive");
    }
    this.tableNumber = tableNumber;
  }

  private static String requireText(String value, String field) {
    Objects.requireNonNull(value, field);
    if (value.isBlank()) {
      throw new IllegalArgumentException(field + " must not be blank");
    }
    return value.trim();
  }

  public String getId() {
    return id;
  }

  public String getGuestName() {
    return guestName;
  }

  public void setGuestName(String guestName) {
    this.guestName = requireText(guestName, "guestName");
  }

  public String getPhone() {
    return phone;
  }

  public void setPhone(String phone) {
    this.phone = requireText(phone, "phone");
  }

  public int getPartySize() {
    return partySize;
  }

  public void setPartySize(int partySize) {
    if (partySize <= 0) {
      throw new IllegalArgumentException("Party size must be positive");
    }
    this.partySize = partySize;
  }

  public LocalDateTime getDateTime() {
    return dateTime;
  }

  public void setDateTime(LocalDateTime dateTime) {
    Objects.requireNonNull(dateTime, "dateTime");
    if (!dateTime.isAfter(LocalDateTime.now())) {
      throw new IllegalArgumentException("Reservation date and time must be in the future");
    }
    this.dateTime = dateTime;
  }

  public int getTableNumber() {
    return tableNumber;
  }

  public void setTableNumber(int tableNumber) {
    if (tableNumber <= 0) {
      throw new IllegalArgumentException("Table number must be positive");
    }
    this.tableNumber = tableNumber;
  }

  public boolean overlaps(LocalDateTime otherStart, Duration slotDuration) {
    Objects.requireNonNull(otherStart, "otherStart");
    Objects.requireNonNull(slotDuration, "slotDuration");
    if (slotDuration.isZero() || slotDuration.isNegative()) {
      throw new IllegalArgumentException("Slot duration must be positive");
    }
    LocalDateTime thisEnd = dateTime.plus(slotDuration);
    LocalDateTime otherEnd = otherStart.plus(slotDuration);
    return dateTime.isBefore(otherEnd) && otherStart.isBefore(thisEnd);
  }
}
