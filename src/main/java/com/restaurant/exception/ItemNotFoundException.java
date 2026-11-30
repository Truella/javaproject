package com.restaurant.exception;

/** Thrown when a menu item id cannot be resolved. */
public class ItemNotFoundException extends RuntimeException {
  public ItemNotFoundException(String message) {
    super(message);
  }
}
