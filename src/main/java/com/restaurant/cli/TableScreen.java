package com.restaurant.cli;

import com.restaurant.model.Table;
import com.restaurant.service.TableService;
import java.util.List;

/**
 * Table management + seating screen. Owner: Stream D (D3).
 * Talks to {@link TableService} only.
 */
public class TableScreen {
  private final TableService tables;
  private final InputHelper in;

  public TableScreen(TableService tables, InputHelper in) {
    this.tables = tables;
    this.in = in;
  }

  public void run() {
    while (true) {
      System.out.println("\n--- Tables: status, seating, and freeing tables ---");
      System.out.println("1. List tables and their status");
      System.out.println("2. Add a table");
      System.out.println("3. Remove a table");
      System.out.println("4. Seat a party (walk-in or reserved)");
      System.out.println("5. Release a table (back to AVAILABLE)");
      System.out.println("0. Back to main menu");
      int choice = in.readInt("Choice");
      try {
        switch (choice) {
          case 1 -> printTables();
          case 2 -> addTable();
          case 3 -> tables.removeTable(in.readInt("Table number", 1));
          case 4 -> seat();
          case 5 -> release();
          case 0 -> {
            return;
          }
          default -> System.out.println("Unknown choice — enter a number 0-5.");
        }
      } catch (IllegalArgumentException | IllegalStateException e) {
        System.out.println("Error: " + e.getMessage());
      }
    }
  }

  public void printTables() {
    List<Table> all = tables.getAllTables();
    if (all.isEmpty()) {
      System.out.println("(no tables)");
      return;
    }
    System.out.printf("%-8s %-10s %-10s%n", "Table", "Capacity", "Status");
    for (Table table : all) {
      System.out.printf("%-8d %-10d %-10s%n",
          table.getTableNumber(), table.getCapacity(), table.getStatus());
    }
  }

  private void addTable() {
    int number = in.readInt("Table number", 1);
    int capacity = in.readInt("Capacity", 1);
    tables.addTable(number, capacity);
    System.out.println("Table " + number + " added.");
  }

  private void seat() {
    int number = in.readInt("Table number", 1);
    tables.seat(number);
    System.out.println("Table " + number + " is now OCCUPIED.");
  }

  private void release() {
    int number = in.readInt("Table number", 1);
    tables.release(number);
    System.out.println("Table " + number + " released.");
  }
}
