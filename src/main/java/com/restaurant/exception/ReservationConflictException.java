package com.restaurant.exception;

/** Thrown when a reservation conflicts with an existing booking for the same table/slot. */
public class ReservationConflictException extends RuntimeException {
  public ReservationConflictException(String message) {
    super(message);
  }
}
