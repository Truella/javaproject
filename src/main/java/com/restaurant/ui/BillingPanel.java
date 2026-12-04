package com.restaurant.ui;

import com.restaurant.billing.BillSplitter;
import com.restaurant.cli.BillPrinter;
import com.restaurant.model.Bill;
import com.restaurant.model.Order;
import com.restaurant.service.BillingService;
import com.restaurant.service.OrderService;
import com.restaurant.service.TableService;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.SpinnerNumberModel;

/**
 * Bill view: show bill, split preview, pay + release.
 * Talks to {@link BillingService}, {@link OrderService}, {@link TableService} only.
 */
public class BillingPanel extends JPanel {
  private final transient OrderService orders;
  private final transient BillingService billing;
  private final transient TableService tables;
  private final JSpinner tableSpinner = new JSpinner(new SpinnerNumberModel(1, 1, 999, 1));
  private final JSpinner splitSpinner = new JSpinner(new SpinnerNumberModel(2, 2, 50, 1));
  private final JTextArea billArea = new JTextArea(20, 50);

  public BillingPanel(OrderService orders, BillingService billing, TableService tables) {
    super(new BorderLayout());
    this.orders = orders;
    this.billing = billing;
    this.tables = tables;
    setBorder(UiTheme.panelPadding());

    JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
    JButton showBtn = new JButton("Show bill");
    JButton splitBtn = new JButton("Split preview");
    JButton payBtn = new JButton("Pay and release");
    controls.add(new JLabel("Table:"));
    controls.add(tableSpinner);
    controls.add(showBtn);
    controls.add(new JLabel("Split by:"));
    controls.add(splitSpinner);
    controls.add(splitBtn);
    controls.add(payBtn);
    add(controls, BorderLayout.NORTH);

    billArea.setEditable(false);
    billArea.setFont(UiTheme.MONO);
    add(new JScrollPane(billArea), BorderLayout.CENTER);

    showBtn.addActionListener(e -> showBill());
    splitBtn.addActionListener(e -> splitPreview());
    payBtn.addActionListener(e -> payAndRelease());
  }

  /** Jump entry point: pre-fill a table and show its bill (used by the Tables tab). */
  public void showTable(int tableNo) {
    tableSpinner.setValue(tableNo);
    showBill();
  }

  private Optional<Order> activeOrder() {
    Optional<Order> active = orders.getActiveOrder((Integer) tableSpinner.getValue());
    if (active.isEmpty()) {
      billArea.setText("(no active order for table " + tableSpinner.getValue() + ")");
    }
    return active;
  }

  private void showBill() {
    activeOrder().ifPresent(order -> {
      try {
        Bill bill = billing.generateBill(order.getId());
        billArea.setText(BillPrinter.format(order, bill));
      } catch (IllegalArgumentException | IllegalStateException ex) {
        error(ex.getMessage());
      }
    });
  }

  private void splitPreview() {
    activeOrder().ifPresent(order -> {
      try {
        Bill bill = billing.generateBill(order.getId());
        int people = (Integer) splitSpinner.getValue();
        List<BigDecimal> shares = BillSplitter.split(bill, people);
        StringBuilder out = new StringBuilder(BillPrinter.format(order, bill));
        out.append("Split x").append(people).append(":\n");
        for (int i = 0; i < shares.size(); i++) {
          out.append("  Person ").append(i + 1).append(": ")
              .append(shares.get(i).toPlainString()).append("\n");
        }
        billArea.setText(out.toString());
      } catch (IllegalArgumentException | IllegalStateException ex) {
        error(ex.getMessage());
      }
    });
  }

  private void payAndRelease() {
    Optional<Order> active = activeOrder();
    if (active.isEmpty()) {
      return;
    }
    Order order = active.get();
    try {
      Bill bill = billing.generateBill(order.getId());
      billArea.setText(BillPrinter.format(order, bill));
      int ok = JOptionPane.showConfirmDialog(this,
          "Confirm payment of " + bill.getGrandTotal().toPlainString() + "?",
          "Pay", JOptionPane.YES_NO_OPTION);
      if (ok != JOptionPane.YES_OPTION) {
        return;
      }
      orders.markPaid(order.getId());
      try {
        tables.release(order.getTableNumber());
        billArea.append("\nPaid. Table " + order.getTableNumber() + " is free.\n");
      } catch (IllegalArgumentException | IllegalStateException ex) {
        billArea.append("\nPaid. Note: table could not be released: "
            + ex.getMessage() + "\n");
      }
    } catch (IllegalArgumentException | IllegalStateException ex) {
      error(ex.getMessage());
    }
  }

  private void error(String text) {
    JOptionPane.showMessageDialog(this, text, "Billing", JOptionPane.ERROR_MESSAGE);
  }
}
