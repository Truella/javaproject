package com.restaurant.cli;

import com.restaurant.model.Reservation;
import com.restaurant.model.Table;
import com.restaurant.service.ReservationService;
import com.restaurant.service.TableService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Reservation screen. Owner: Stream D (D3).
 * Talks to {@link ReservationService} and {@link TableService} only.
 */
public class ReservationScreen {
  private final ReservationService reservations;
  private final TableService tables;
  private final InputHelper in;

  public ReservationScreen(ReservationService reservations, TableService tables, InputHelper in) {
    this.reservations = reservations;
    this.tables = tables;
    this.in = in;
  }

  public void run() {
    while (true) {
      System.out.println("\n--- Reservations: book, list, and cancel ---");
      System.out.println("1. List reservations on a date");
      System.out.println("2. Make a reservation (we suggest a table that fits)");
      System.out.println("3. Cancel a reservation");
      System.out.println("0. Back to main menu");
      int choice = in.readInt("Choice");
      try {
        switch (choice) {
          case 1 -> listByDate(in.readDate("Date"));
          case 2 -> reserve();
          case 3 -> cancel();
          case 0 -> {
            return;
          }
          default -> System.out.println("Unknown choice — enter a number 0-3.");
        }
      } catch (IllegalArgumentException | IllegalStateException e) {
        System.out.println("Error: " + e.getMessage());
      }
    }
  }

  private void listByDate(LocalDate date) {
    List<Reservation> list = reservations.listByDate(date);
    if (list.isEmpty()) {
      System.out.println("(no reservations on " + date + ")");
      return;
    }
    System.out.printf("%-10s %-16s %-14s %-6s %-6s %s%n",
        "Id", "When", "Guest", "Party", "Table", "Phone");
    for (Reservation r : list) {
      System.out.printf("%-10s %-16s %-14s %-6d %-6d %s%n",
          r.getId().substring(0, 8), r.getDateTime().toString(),
          trim(r.getGuestName(), 14), r.getPartySize(), r.getTableNumber(), r.getPhone());
    }
  }

  private void reserve() {
    String guest = in.readString("Guest name");
    String phone = in.readString("Phone");
    int partySize = in.readInt("Party size", 1);
    LocalDateTime when = in.readDateTime("Date and time");
    List<Table> options = suggestTables(when, partySize);
    if (options.isEmpty()) {
      System.out.println("No tables fit that party at that time.");
      return;
    }
    System.out.println("Suggested tables (best fit first):");
    for (int i = 0; i < options.size(); i++) {
      Table t = options.get(i);
      System.out.printf("  %d. Table %d (seats %d, %s)%n",
          i + 1, t.getTableNumber(), t.getCapacity(), t.getStatus());
    }
    int pick = in.readInt("Pick table number from the list above (0 to cancel)", 0);
    if (pick == 0 || pick > options.size()) {
      return;
    }
    Reservation created = reservations.reserve(
        guest, phone, partySize, when, options.get(pick - 1).getTableNumber());
    System.out.println("Reserved table " + created.getTableNumber()
        + " for " + guest + " (id " + created.getId().substring(0, 8) + ").");
  }

  private void cancel() {
    LocalDate date = in.readDate("Date of the reservation");
    List<Reservation> list = reservations.listByDate(date);
    if (list.isEmpty()) {
      System.out.println("(no reservations on " + date + ")");
      return;
    }
    for (int i = 0; i < list.size(); i++) {
      Reservation r = list.get(i);
      System.out.printf("  %d. %s  %s (party %d, table %d)%n",
          i + 1, r.getDateTime().toString(), r.getGuestName(),
          r.getPartySize(), r.getTableNumber());
    }
    int pick = in.readInt("Pick reservation (0 to cancel)", 0);
    if (pick == 0 || pick > list.size()) {
      return;
    }
    reservations.cancel(list.get(pick - 1).getId());
    System.out.println("Reservation cancelled.");
  }

  private List<Table> suggestTables(LocalDateTime when, int partySize) {
    try {
      return tables.getAvailableTables(when, partySize);
    } catch (IllegalArgumentException e) {
      System.out.println("Error: " + e.getMessage());
      return List.of();
    }
  }

  private static String trim(String text, int max) {
    return text.length() <= max ? text : text.substring(0, max - 1) + "~";
  }
}
