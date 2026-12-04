package com.restaurant.ui;

import com.restaurant.service.BillingService;
import com.restaurant.service.MenuService;
import com.restaurant.service.OrderService;
import com.restaurant.service.ReservationService;
import com.restaurant.service.TableService;
import javax.swing.SwingUtilities;

/**
 * App launcher for the desktop UI. Owner: Stream D (Phase 2).
 * Receives wired services from {@code App}; shows {@link MainWindow} on the EDT.
 */
public final class UiLauncher {
  private UiLauncher() {}

  public static void launch(MenuService menus, TableService tables,
      ReservationService reservations, OrderService orders, BillingService billing) {
    SwingUtilities.invokeLater(() -> {
      MainWindow window = new MainWindow(menus, tables, reservations, orders, billing);
      window.setVisible(true);
    });
  }
}
