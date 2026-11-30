package com.restaurant;

import com.restaurant.cli.MainMenu;

/**
 * Entry point + manual DI wiring. Owner: Stream D (D4).
 * Phase 0: prints a stub banner. D4 wires repositories -> services -> CLI.
 */
public class App {
  public static void main(String[] args) {
    System.out.println("Restaurant Table Reservation & Ordering System (Phase 0 skeleton).");
    System.out.println("See docs/scope.md and docs/build-plan.md. CLI arrives in Stream D.");
    // TODO(Stream D, D4): instantiate repositories, services, InputHelper, MainMenu; run loop.
    new MainMenu().run();
  }
}
