package com.restaurant.ui;

import com.restaurant.service.BillingService;
import com.restaurant.service.MenuService;
import com.restaurant.service.OrderService;
import com.restaurant.service.ReservationService;
import com.restaurant.service.TableService;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.WindowConstants;

/**
 * Main window with sidebar navigation (web/mobile-style).
 * Owner: Stream D (Phase 2). Wires services to panels; no business logic here.
 */
public class MainWindow extends JFrame {
  private final transient TableService tables;
  private final transient OrderService orders;
  private final JLabel statusBar = new JLabel("Ready.");
  private final CardLayout cards = new CardLayout();
  private final JPanel cardPanel = new JPanel(cards);
  private final Map<String, JButton> navButtons = new LinkedHashMap<>();
  private String current = "";

  public MainWindow(MenuService menus, TableService tables,
      ReservationService reservations, OrderService orders, BillingService billing) {
    super("Restaurant Reservation & Ordering");
    setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
    setLayout(new BorderLayout());
    getContentPane().setBackground(UiTheme.BACKGROUND);
    this.tables = tables;
    this.orders = orders;

    TablesPanel tablesPanel = new TablesPanel(tables);
    ReservationsPanel reservationsPanel = new ReservationsPanel(reservations, tables);
    OrdersPanel ordersPanel = new OrdersPanel(orders, menus, billing);
    BillingPanel billingPanel = new BillingPanel(orders, billing, tables);
    MenuPanel menuPanel = new MenuPanel(menus);

    cardPanel.add(tablesPanel, "Tables");
    cardPanel.add(reservationsPanel, "Reservations");
    cardPanel.add(ordersPanel, "Orders");
    cardPanel.add(billingPanel, "Billing");
    cardPanel.add(menuPanel, "Menu");

    tablesPanel.setOnSeatAndOrder(tableNo -> {
      try {
        tables.seat(tableNo);
      } catch (IllegalArgumentException | IllegalStateException ex) {
        statusBar.setText("Could not seat table " + tableNo + ": " + ex.getMessage());
        javax.swing.JOptionPane.showMessageDialog(this,
            "Could not seat table " + tableNo + ": " + ex.getMessage(),
            "Tables", javax.swing.JOptionPane.ERROR_MESSAGE);
        return;
      }
      try {
        orders.openOrder(tableNo);
      } catch (IllegalArgumentException | IllegalStateException alreadyOpen) {
        // Table already has an order — just continue to it.
      }
      show("Orders", tablesPanel, ordersPanel, menuPanel);
      ordersPanel.showTable(tableNo);
    });
    tablesPanel.setOnBillTable(tableNo -> {
      show("Billing", tablesPanel, ordersPanel, menuPanel);
      billingPanel.showTable(tableNo);
    });

    JPanel sidebar = new JPanel(new GridLayout(0, 1, 0, 6));
    sidebar.setBorder(BorderFactory.createEmptyBorder(
        UiTheme.PAD, UiTheme.PAD, UiTheme.PAD, UiTheme.PAD));
    sidebar.setPreferredSize(new Dimension(160, 0));
    for (String name : new String[]{"Tables", "Reservations", "Orders", "Billing", "Menu"}) {
      JButton btn = new JButton(name);
      btn.setFocusable(false);
      btn.addActionListener(e -> show(name, tablesPanel, ordersPanel, menuPanel));
      navButtons.put(name, btn);
      sidebar.add(btn);
    }
    add(sidebar, BorderLayout.WEST);

    JLabel header = new JLabel("Restaurant");
    header.setFont(UiTheme.HEADER);
    header.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
    add(header, BorderLayout.NORTH);

    add(cardPanel, BorderLayout.CENTER);

    statusBar.setBorder(UiTheme.panelPadding());
    add(statusBar, BorderLayout.SOUTH);

    show("Tables", tablesPanel, ordersPanel, menuPanel);
    setSize(1024, 680);
    setLocationByPlatform(true);
  }

  private void show(String name, TablesPanel tablesPanel,
      OrdersPanel ordersPanel, MenuPanel menuPanel) {
    current = name;
    cards.show(cardPanel, name);
    navButtons.forEach((key, btn) -> btn.setEnabled(!key.equals(current)));
    statusBar.setText(name);
    if (name.equals("Orders")) {
      ordersPanel.reloadMenu();
    } else if (name.equals("Tables")) {
      tablesPanel.reload();
    } else if (name.equals("Menu")) {
      menuPanel.reload();
    }
  }
}
