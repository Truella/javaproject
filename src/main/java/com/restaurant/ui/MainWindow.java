package com.restaurant.ui;

import com.restaurant.service.BillingService;
import com.restaurant.service.MenuService;
import com.restaurant.service.OrderService;
import com.restaurant.service.ReservationService;
import com.restaurant.service.TableService;
import java.awt.BorderLayout;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JTabbedPane;
import javax.swing.WindowConstants;

/**
 * Main window + tab navigation. Owner: Stream D (Phase 2).
 * Wires already-built services to panels; no business logic here.
 */
public class MainWindow extends JFrame {
  private final JLabel statusBar = new JLabel("Ready.");

  public MainWindow(MenuService menus, TableService tables,
      ReservationService reservations, OrderService orders, BillingService billing) {
    super("Restaurant Reservation & Ordering");
    setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
    setLayout(new BorderLayout());
    getContentPane().setBackground(UiTheme.BACKGROUND);

    TablesPanel tablesPanel = new TablesPanel(tables);
    ReservationsPanel reservationsPanel = new ReservationsPanel(reservations, tables);
    OrdersPanel ordersPanel = new OrdersPanel(orders, menus, billing);
    BillingPanel billingPanel = new BillingPanel(orders, billing, tables);
    MenuPanel menuPanel = new MenuPanel(menus);

    JTabbedPane tabs = new JTabbedPane();
    tabs.addTab("Tables", tablesPanel);
    tabs.addTab("Reservations", reservationsPanel);
    tabs.addTab("Orders", ordersPanel);
    tabs.addTab("Billing", billingPanel);
    tabs.addTab("Menu", menuPanel);
    // Refresh the order screen's menu copy whenever the user switches to it.
    tabs.addChangeListener(e -> {
      if (tabs.getSelectedComponent() == ordersPanel) {
        ordersPanel.reloadMenu();
      } else if (tabs.getSelectedComponent() == tablesPanel) {
        tablesPanel.reload();
      } else if (tabs.getSelectedComponent() == menuPanel) {
        menuPanel.reload();
      }
    });
    add(tabs, BorderLayout.CENTER);

    statusBar.setBorder(UiTheme.panelPadding());
    add(statusBar, BorderLayout.SOUTH);

    setSize(960, 640);
    setLocationByPlatform(true);
  }
}
