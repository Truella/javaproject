package com.restaurant.ui;

import com.restaurant.model.Table;
import com.restaurant.service.TableService;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.border.LineBorder;

/**
 * Table floor view: tile per table, colour-coded by status (tap a tile to select it).
 * Talks to {@link TableService} only.
 */
public class TablesPanel extends JPanel {
  private final transient TableService tables;
  private final JPanel floor = new JPanel();
  private final JLabel status = new JLabel(" ");
  private final JSpinner tableNo = new JSpinner(new SpinnerNumberModel(1, 1, 999, 1));
  private Consumer<Integer> onSeatAndOrder = n -> {};
  private Consumer<Integer> onBillTable = n -> {};

  /** Jump action: seat the table, open its order, and switch to the Orders tab. */
  public void setOnSeatAndOrder(Consumer<Integer> action) {
    this.onSeatAndOrder = action;
  }

  /** Jump action: switch to the Billing tab with this table pre-filled. */
  public void setOnBillTable(Consumer<Integer> action) {
    this.onBillTable = action;
  }

  public TablesPanel(TableService tables) {
    super(new BorderLayout(UiTheme.TILE_HGAP, UiTheme.TILE_VGAP));
    this.tables = tables;
    setBorder(UiTheme.panelPadding());

    floor.setLayout(new GridLayout(0, 4, UiTheme.TILE_HGAP, UiTheme.TILE_VGAP));
    add(new JScrollPane(floor), BorderLayout.CENTER);

    JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
    JSpinner capacity = new JSpinner(new SpinnerNumberModel(2, 1, 50, 1));
    JButton refresh = new JButton("Refresh");
    JButton add = new JButton("Add");
    JButton remove = new JButton("Remove");
    JButton seat = new JButton("Seat");
    JButton release = new JButton("Release");
    JButton seatAndOrder = new JButton("Seat & order \u2192");
    seatAndOrder.setToolTipText("Seat this table, open its order, and jump to Orders");
    JButton billTable = new JButton("Bill table \u2192");
    billTable.setToolTipText("Jump to Billing for this table");
    controls.add(new JLabel("Table:"));
    controls.add(tableNo);
    controls.add(new JLabel("Seats:"));
    controls.add(capacity);
    controls.add(add);
    controls.add(remove);
    controls.add(seat);
    controls.add(release);
    controls.add(seatAndOrder);
    controls.add(billTable);
    controls.add(refresh);
    add(controls, BorderLayout.NORTH);

    JLabel legend = new JLabel(
        "\u25A0 Available   \u25A0 Reserved   \u25A0 Occupied  (tap a tile to select)");
    legend.setForeground(java.awt.Color.DARK_GRAY);
    JPanel south = new JPanel(new BorderLayout());
    south.add(legend, BorderLayout.NORTH);
    south.add(status, BorderLayout.SOUTH);
    add(south, BorderLayout.SOUTH);

    refresh.addActionListener(e -> reload());
    add.addActionListener(e -> call(() -> {
      tables.addTable((Integer) tableNo.getValue(), (Integer) capacity.getValue());
      reload();
    }));
    remove.addActionListener(e -> call(() -> {
      tables.removeTable((Integer) tableNo.getValue());
      reload();
    }));
    seat.addActionListener(e -> call(() -> {
      tables.seat((Integer) tableNo.getValue());
      reload();
    }));
    release.addActionListener(e -> call(() -> {
      tables.release((Integer) tableNo.getValue());
      reload();
    }));
    seatAndOrder.addActionListener(e -> onSeatAndOrder.accept((Integer) tableNo.getValue()));
    billTable.addActionListener(e -> onBillTable.accept((Integer) tableNo.getValue()));
    reload();
  }

  public final void reload() {
    try {
      List<Table> all = tables.getAllTables();
      floor.removeAll();
      for (Table t : all) {
        floor.add(tile(t));
      }
      if (all.isEmpty()) {
        floor.add(new JLabel("(no tables yet — add one above)"));
      }
      floor.revalidate();
      floor.repaint();
      status.setText(all.size() + " table(s).");
    } catch (IllegalArgumentException | IllegalStateException ex) {
      status.setText("Error: " + ex.getMessage());
      JOptionPane.showMessageDialog(this, ex.getMessage(), "Tables",
          JOptionPane.ERROR_MESSAGE);
    }
  }

  private JButton tile(Table t) {
    String label = "<html><center>T" + t.getTableNumber()
        + "<br>seats " + t.getCapacity()
        + "<br>" + t.getStatus().name() + "</center></html>";
    JButton tile = new JButton(label);
    tile.setFont(UiTheme.TILE);
    tile.setBackground(UiTheme.statusTint(t.getStatus().name()));
    tile.setBorder(new LineBorder(UiTheme.statusColor(t.getStatus().name()), 2));
    tile.setToolTipText("Table " + t.getTableNumber() + ", " + t.getStatus().name()
        + " — click to select");
    tile.addActionListener(e -> tableNo.setValue(t.getTableNumber()));
    return tile;
  }

  private void call(Runnable action) {
    try {
      action.run();
      status.setText("OK");
    } catch (IllegalArgumentException | IllegalStateException ex) {
      status.setText("Error: " + ex.getMessage());
      JOptionPane.showMessageDialog(this, ex.getMessage(), "Tables",
          JOptionPane.ERROR_MESSAGE);
    }
  }
}
