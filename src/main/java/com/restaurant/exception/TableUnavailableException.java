package com.restaurant.exception;

/** Thrown when an operation needs a table that is not in the required state. */
public class TableUnavailableException extends RuntimeException {
  public TableUnavailableException(String message) {
    super(message);
  }
}
