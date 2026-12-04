package com.restaurant.ui;

import com.restaurant.model.Table;
import com.restaurant.service.TableService;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.SpinnerNumberModel;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

/**
 * Table floor view: colour-coded status, add/remove/seat/release.
 * Talks to {@link TableService} only.
 */
public class TablesPanel extends JPanel {
  private final transient TableService tables;
  private final TablesModel model = new TablesModel();
  private final JLabel status = new JLabel(" ");

  public TablesPanel(TableService tables) {
    super(new BorderLayout());
    this.tables = tables;
    setBorder(UiTheme.panelPadding());

    JTable grid = new JTable(model);
    grid.getColumnModel().getColumn(2).setCellRenderer(new StatusRenderer());
    add(new JScrollPane(grid), BorderLayout.CENTER);

    JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
    JSpinner tableNo = new JSpinner(new SpinnerNumberModel(1, 1, 999, 1));
    JSpinner capacity = new JSpinner(new SpinnerNumberModel(2, 1, 50, 1));
    JButton refresh = new JButton("Refresh");
    JButton add = new JButton("Add");
    JButton remove = new JButton("Remove");
    JButton seat = new JButton("Seat");
    JButton release = new JButton("Release");
    controls.add(new JLabel("Table:"));
    controls.add(tableNo);
    controls.add(new JLabel("Seats:"));
    controls.add(capacity);
    controls.add(add);
    controls.add(remove);
    controls.add(seat);
    controls.add(release);
    controls.add(refresh);
    add(controls, BorderLayout.NORTH);
    add(status, BorderLayout.SOUTH);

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
    reload();
  }

  public void reload() {
    call(() -> model.setRows(tables.getAllTables()));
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

  private static final class TablesModel extends AbstractTableModel {
    private List<Table> rows = List.of();
    private final String[] cols = {"Table", "Capacity", "Status"};

    void setRows(List<Table> rows) {
      this.rows = List.copyOf(rows);
      fireTableDataChanged();
    }

    @Override public int getRowCount() { return rows.size(); }
    @Override public int getColumnCount() { return cols.length; }
    @Override public String getColumnName(int c) { return cols[c]; }
    @Override public Object getValueAt(int r, int c) {
      Table t = rows.get(r);
      return switch (c) {
        case 0 -> t.getTableNumber();
        case 1 -> t.getCapacity();
        default -> t.getStatus().name();
      };
    }
  }

  private static final class StatusRenderer extends DefaultTableCellRenderer {
    @Override
    public Component getTableCellRendererComponent(JTable table, Object value,
        boolean selected, boolean focus, int row, int col) {
      Component c = super.getTableCellRendererComponent(
          table, value, selected, focus, row, col);
      if (!selected && value != null) {
        c.setForeground(UiTheme.statusColor(value.toString()));
      } else {
        c.setForeground(selected ? Color.WHITE : Color.BLACK);
      }
      return c;
    }
  }
}
