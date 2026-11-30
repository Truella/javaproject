package com.restaurant.model;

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
    this.id = Objects.requireNonNull(id, "id");
    this.guestName = Objects.requireNonNull(guestName, "guestName");
    this.phone = Objects.requireNonNull(phone, "phone");
    this.partySize = partySize;
    this.dateTime = Objects.requireNonNull(dateTime, "dateTime");
    this.tableNumber = tableNumber;
  }

  public String getId() {
    return id;
  }

  public String getGuestName() {
    return guestName;
  }

  public void setGuestName(String guestName) {
    this.guestName = Objects.requireNonNull(guestName, "guestName");
  }

  public String getPhone() {
    return phone;
  }

  public void setPhone(String phone) {
    this.phone = Objects.requireNonNull(phone, "phone");
  }

  public int getPartySize() {
    return partySize;
  }

  public void setPartySize(int partySize) {
    this.partySize = partySize;
  }

  public LocalDateTime getDateTime() {
    return dateTime;
  }

  public void setDateTime(LocalDateTime dateTime) {
    this.dateTime = Objects.requireNonNull(dateTime, "dateTime");
  }

  public int getTableNumber() {
    return tableNumber;
  }

  public void setTableNumber(int tableNumber) {
    this.tableNumber = tableNumber;
  }

  // TODO(Stream C, C2/C3): validation (future date, partySize > 0) + slot/conflict rules.
}
