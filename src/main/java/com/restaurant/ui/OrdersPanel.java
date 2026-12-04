package com.restaurant.ui;

import com.restaurant.cli.BillPrinter;
import com.restaurant.model.Bill;
import com.restaurant.model.MenuCategory;
import com.restaurant.model.MenuItem;
import com.restaurant.model.Order;
import com.restaurant.model.OrderLine;
import com.restaurant.service.BillingService;
import com.restaurant.service.MenuService;
import com.restaurant.service.OrderService;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;

/**
 * Order screen: pick table, open order, add items by category, live bill.
 * Talks to {@link OrderService}, {@link MenuService}, {@link BillingService} only.
 * Quantity change = remove line + add line with same note (service has no update op).
 */
public class OrdersPanel extends JPanel {
  private final transient OrderService orders;
  private final transient MenuService menus;
  private final transient BillingService billing;

  private final JSpinner tableSpinner = new JSpinner(new SpinnerNumberModel(1, 1, 999, 1));
  private final DefaultComboBoxModel<String> categoryNames = new DefaultComboBoxModel<>();
  private final JComboBox<String> categoryBox = new JComboBox<>(categoryNames);
  private final DefaultListModel<String> itemModel = new DefaultListModel<>();
  private final List<MenuItem> shownItems = new ArrayList<>();
  private final List<MenuCategory> categories = new ArrayList<>();
  private final DefaultListModel<String> lineModel = new DefaultListModel<>();
  private List<OrderLine> shownLines = new ArrayList<>();
  private final JSpinner qtySpinner = new JSpinner(new SpinnerNumberModel(1, 1, 50, 1));
  private final JTextField noteField = new JTextField(10);
  private final JTextArea billArea = new JTextArea(14, 42);
  private final JLabel orderLabel = new JLabel("No active order.");

  public OrdersPanel(OrderService orders, MenuService menus, BillingService billing) {
    super(new BorderLayout());
    this.orders = orders;
    this.menus = menus;
    this.billing = billing;
    setBorder(UiTheme.panelPadding());

    JPanel top = new JPanel(new GridLayout(0, 1));
    JPanel row0 = new JPanel(new FlowLayout(FlowLayout.LEFT));
    JButton openBtn = new JButton("Open order");
    JButton loadBtn = new JButton("Load active");
    row0.add(new JLabel("Table:"));
    row0.add(tableSpinner);
    row0.add(openBtn);
    row0.add(loadBtn);
    row0.add(orderLabel);
    top.add(row0);

    JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT));
    JList<String> itemList = new JList<>(itemModel);
    JScrollPane itemScroll = new JScrollPane(itemList);
    JButton addBtn = new JButton("Add selected x qty");
    row1.add(new JLabel("Category:"));
    row1.add(categoryBox);
    row1.add(qtySpinner);
    row1.add(noteField);
    noteField.setToolTipText("Note (optional)");
    row1.add(addBtn);
    top.add(row1);
    add(top, BorderLayout.NORTH);

    JList<String> lineList = new JList<>(lineModel);
    JPanel mid = new JPanel(new BorderLayout());
    mid.add(new JScrollPane(itemList), BorderLayout.WEST);
    itemScroll.setPreferredSize(new java.awt.Dimension(260, 160));
    JPanel lineBtns = new JPanel(new FlowLayout(FlowLayout.LEFT));
    JButton removeBtn = new JButton("Remove line");
    JButton qtyBtn = new JButton("Set quantity");
    lineBtns.add(removeBtn);
    lineBtns.add(qtyBtn);
    JPanel center = new JPanel(new BorderLayout());
    center.add(new JScrollPane(lineList), BorderLayout.CENTER);
    center.add(lineBtns, BorderLayout.SOUTH);
    mid.add(center, BorderLayout.CENTER);

    billArea.setEditable(false);
    billArea.setFont(UiTheme.MONO);
    JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, mid,
        new JScrollPane(billArea));
    split.setResizeWeight(0.5);
    add(split, BorderLayout.CENTER);

    categoryBox.addActionListener(e -> renderItems());
    openBtn.addActionListener(e -> {
      try {
        Order created = orders.openOrder((Integer) tableSpinner.getValue());
        orderLabel.setText("Order " + shortId(created.getId()) + " OPEN");
        refreshLines();
      } catch (IllegalArgumentException | IllegalStateException ex) {
        error(ex.getMessage());
      }
    });
    loadBtn.addActionListener(e -> refreshLines());
    addBtn.addActionListener(e -> {
      int idx = itemList.getSelectedIndex();
      if (idx < 0 || idx >= shownItems.size()) {
        error("Select a menu item first.");
        return;
      }
      Optional<Order> active = activeOrder();
      if (active.isEmpty()) {
        error("No active order for this table. Open one first.");
        return;
      }
      try {
        orders.addItem(active.get().getId(), shownItems.get(idx).getId(),
            (Integer) qtySpinner.getValue(), noteField.getText());
        noteField.setText("");
        refreshLines();
      } catch (IllegalArgumentException | IllegalStateException ex) {
        error(ex.getMessage());
      }
    });
    removeBtn.addActionListener(e -> {
      int idx = lineList.getSelectedIndex();
      Optional<Order> active = activeOrder();
      if (idx < 0 || idx >= shownLines.size() || active.isEmpty()) {
        error("Select a line with an active order loaded.");
        return;
      }
      try {
        orders.removeLine(active.get().getId(), shownLines.get(idx).getId());
        refreshLines();
      } catch (IllegalArgumentException | IllegalStateException ex) {
        error(ex.getMessage());
      }
    });
    qtyBtn.addActionListener(e -> {
      int idx = lineList.getSelectedIndex();
      Optional<Order> active = activeOrder();
      if (idx < 0 || idx >= shownLines.size() || active.isEmpty()) {
        error("Select a line with an active order loaded.");
        return;
      }
      String input = JOptionPane.showInputDialog(this, "New quantity (0 removes):",
          shownLines.get(idx).getQuantity());
      if (input == null) {
        return;
      }
      try {
        int qty = Integer.parseInt(input.trim());
        OrderLine line = shownLines.get(idx);
        orders.removeLine(active.get().getId(), line.getId());
        if (qty > 0) {
          orders.addItem(active.get().getId(), line.getItem().getId(), qty, line.getNote());
        }
        refreshLines();
      } catch (IllegalArgumentException | IllegalStateException ex) {
        error("Bad quantity: " + ex.getMessage());
      }
    });
    reloadMenu();
  }

  private Optional<Order> activeOrder() {
    return orders.getActiveOrder((Integer) tableSpinner.getValue());
  }

  public final void reloadMenu() {    try {
      categories.clear();
      categories.addAll(menus.getCategories());
      categories.sort(Comparator.comparing(MenuCategory::getName));
      categoryNames.removeAllElements();
      for (MenuCategory c : categories) {
        categoryNames.addElement(c.getName());
      }
      renderItems();
    } catch (IllegalArgumentException | IllegalStateException ex) {
      error(ex.getMessage());
    }
  }

  private void renderItems() {
    itemModel.clear();
    shownItems.clear();
    List<MenuItem> all = new ArrayList<>();
    for (MenuCategory c : categories) {
      all.addAll(c.getItems());
    }
    all.sort(Comparator.comparing(MenuItem::getName));
    int idx = categoryBox.getSelectedIndex();
    if (idx >= 0 && idx < categories.size()) {
      String want = categories.get(idx).getId();
      all.removeIf(i -> !i.getCategory().getId().equals(want));
    }
    shownItems.addAll(all);
    for (MenuItem i : all) {
      itemModel.addElement(i.getName() + "  " + i.getPrice().toPlainString());
    }
  }

  /** Jump entry point: pre-fill a table and load its order (used by the Tables tab). */
  public void showTable(int tableNo) {
    tableSpinner.setValue(tableNo);
    refreshLines();
  }

  private void refreshLines() {
    try {
      Optional<Order> active = activeOrder();
      if (active.isEmpty()) {
        orderLabel.setText("No active order.");
        lineModel.clear();
        shownLines = List.of();
        billArea.setText("(no active order for table " + tableSpinner.getValue() + ")");
        return;
      }
      Order order = active.get();
      orderLabel.setText("Order " + shortId(order.getId()) + " " + order.getStatus());
      shownLines = new ArrayList<>(order.getLines());
      lineModel.clear();
      for (OrderLine l : shownLines) {
        lineModel.addElement(l.getQuantity() + " x " + l.getItem().getName()
            + (l.getNote().isBlank() ? "" : " (" + l.getNote().trim() + ")"));
      }
      Bill bill = billing.generateBill(order.getId());
      billArea.setText(BillPrinter.format(order, bill));
    } catch (IllegalArgumentException | IllegalStateException ex) {
      error(ex.getMessage());
    }
  }

  private void error(String text) {
    JOptionPane.showMessageDialog(this, text, "Orders", JOptionPane.ERROR_MESSAGE);
  }

  private static String shortId(String id) {
    return id.length() <= 8 ? id : id.substring(0, 8);
  }
}
