package com.restaurant.cli;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.NoSuchElementException;
import java.util.Scanner;

/**
 * Safe console input helpers. Owner: Stream D (D1).
 * Every reader re-prompts on bad input and never propagates parse exceptions;
 * end-of-input is reported as {@link EndOfInputException} so the menu can exit cleanly.
 */
public class InputHelper {
  private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
  private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

  private final Scanner scanner;

  public InputHelper(Scanner scanner) {
    this.scanner = scanner;
  }

  /** Non-blank line. */
  public String readString(String prompt) {
    while (true) {
      String line = readLine(prompt);
      if (!line.isBlank()) {
        return line.trim();
      }
      System.out.println("Please enter a non-empty value.");
    }
  }

  /** Any int. */
  public int readInt(String prompt) {
    while (true) {
      String line = readLine(prompt);
      try {
        return Integer.parseInt(line.trim());
      } catch (NumberFormatException e) {
        System.out.println("Not a number, try again (e.g. 4).");
      }
    }
  }

  /** Int >= min. */
  public int readInt(String prompt, int min) {
    while (true) {
      int value = readInt(prompt);
      if (value >= min) {
        return value;
      }
      System.out.println("Must be >= " + min + ", try again.");
    }
  }

  /** Money amount >= 0. */
  public BigDecimal readMoney(String prompt) {
    while (true) {
      String line = readLine(prompt + " (e.g. 12.50)");
      try {
        BigDecimal value = new BigDecimal(line.trim());
        if (value.compareTo(BigDecimal.ZERO) < 0) {
          System.out.println("Must be >= 0, try again.");
          continue;
        }
        return value;
      } catch (NumberFormatException e) {
        System.out.println("Not an amount, try again (e.g. 12.50).");
      }
    }
  }

  /** Date as yyyy-MM-dd. */
  public LocalDate readDate(String prompt) {
    while (true) {
      String line = readLine(prompt + " [yyyy-MM-dd]");
      try {
        return LocalDate.parse(line.trim(), DATE);
      } catch (DateTimeParseException e) {
        System.out.println("Bad date, use yyyy-MM-dd (e.g. 2026-12-25).");
      }
    }
  }

  /** Date-time as yyyy-MM-dd HH:mm. */
  public LocalDateTime readDateTime(String prompt) {
    while (true) {
      String line = readLine(prompt + " [yyyy-MM-dd HH:mm]");
      try {
        return LocalDateTime.parse(line.trim(), DATE_TIME);
      } catch (DateTimeParseException e) {
        System.out.println("Bad date/time, use yyyy-MM-dd HH:mm (e.g. 2026-12-25 19:00).");
      }
    }
  }

  /** Yes/no question, accepts y/n (case-insensitive). */
  public boolean confirm(String prompt) {
    while (true) {
      String line = readLine(prompt + " [y/n]");
      if (line.equalsIgnoreCase("y") || line.equalsIgnoreCase("yes")) {
        return true;
      }
      if (line.equalsIgnoreCase("n") || line.equalsIgnoreCase("no")) {
        return false;
      }
      System.out.println("Please answer y or n.");
    }
  }

  /** Optional free text (blank allowed, never re-prompts). */
  public String readOptionalString(String prompt) {
    return readLine(prompt).trim();
  }

  private String readLine(String prompt) {
    System.out.print(prompt + ": ");
    try {
      return scanner.nextLine();
    } catch (NoSuchElementException | IllegalStateException e) {
      throw new EndOfInputException();
    }
  }

  /** Thrown when stdin closes; the menu loop turns this into a clean exit. */
  public static class EndOfInputException extends RuntimeException {
  }
}
