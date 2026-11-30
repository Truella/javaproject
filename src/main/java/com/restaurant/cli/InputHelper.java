package com.restaurant.cli;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Scanner;

/**
 * Safe console input helpers. Owner: Stream D (D1).
 * Phase 0 stub: signatures only, logic in D1.
 */
public class InputHelper {
  private final Scanner scanner;

  public InputHelper(Scanner scanner) {
    this.scanner = scanner;
  }

  // TODO(Stream D, D1): readInt, readString, readMoney, readDate, yes/no confirm with re-prompt.
  public String readString(String prompt) {
    throw new UnsupportedOperationException("Stream D TODO: readString");
  }

  public int readInt(String prompt) {
    throw new UnsupportedOperationException("Stream D TODO: readInt");
  }

  public BigDecimal readMoney(String prompt) {
    throw new UnsupportedOperationException("Stream D TODO: readMoney");
  }

  public LocalDate readDate(String prompt) {
    throw new UnsupportedOperationException("Stream D TODO: readDate");
  }

  public LocalDateTime readDateTime(String prompt) throws DateTimeParseException {
    throw new UnsupportedOperationException("Stream D TODO: readDateTime");
  }
}
