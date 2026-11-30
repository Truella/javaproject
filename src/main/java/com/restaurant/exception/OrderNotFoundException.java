package com.restaurant.exception;

/** Thrown when an order id cannot be resolved. */
public class OrderNotFoundException extends RuntimeException {
  public OrderNotFoundException(String message) {
    super(message);
  }
}
