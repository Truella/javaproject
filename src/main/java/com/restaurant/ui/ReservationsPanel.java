package com.restaurant.ui;

import com.restaurant.model.Reservation;
import com.restaurant.model.Table;
import com.restaurant.service.ReservationService;
import com.restaurant.service.TableService;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;

/**
 * Reservation form + list-by-date. Talks to
 * {@link ReservationService} and {@link TableService} only.
 */
public class ReservationsPanel extends JPanel {
  private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE;
  private static final DateTimeFormatter DATETIME_FMT =
      DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

  private final transient ReservationService reservations;
  private final transient TableService tables;
  private final JTextField dateField = new JTextField(LocalDate.now().toString(), 12);
  private final JTextField guestField = new JTextField(12);
  private final JTextField phoneField = new JTextField(10);
  private final JTextField whenField = new JTextField(16);
  private final JSpinner partySpinner = new JSpinner(new SpinnerNumberModel(2, 1, 50, 1));
  private final JComboBox<String> tableBox = new JComboBox<>();
  private final DefaultListModel<String> listModel = new DefaultListModel<>();
  private final List<Reservation> shown = new ArrayList<>();
  private final JTextArea info = new JTextArea(4, 40);

  public ReservationsPanel(ReservationService reservations, TableService tables) {
    super(new BorderLayout());
    this.reservations = reservations;
    this.tables = tables;
    setBorder(UiTheme.panelPadding());

    JPanel top = new JPanel(new GridLayout(0, 1, 4, 4));
    JPanel dateRow = new JPanel(new FlowLayout(FlowLayout.LEFT));
    JButton listBtn = new JButton("List by date (yyyy-MM-dd)");
    dateRow.add(new JLabel("Date:"));
    dateRow.add(dateField);
    dateRow.add(listBtn);
    top.add(dateRow);

    JPanel form = new JPanel(new FlowLayout(FlowLayout.LEFT));
    form.add(new JLabel("Guest:"));
    form.add(guestField);
    form.add(new JLabel("Phone:"));
    form.add(phoneField);
    form.add(new JLabel("Party:"));
    form.add(partySpinner);
    top.add(form);

    JPanel whenRow = new JPanel(new FlowLayout(FlowLayout.LEFT));
    JButton checkBtn = new JButton("Check availability");
    JButton reserveBtn = new JButton("Reserve");
    JButton cancelBtn = new JButton("Cancel selected");
    whenRow.add(new JLabel("When (yyyy-MM-dd HH:mm):"));
    whenRow.add(whenField);
    whenRow.add(new JLabel("Table:"));
    whenRow.add(tableBox);
    whenRow.add(checkBtn);
    whenRow.add(reserveBtn);
    whenRow.add(cancelBtn);
    top.add(whenRow);
    add(top, BorderLayout.NORTH);

    JList<String> list = new JList<>(listModel);
    add(new JScrollPane(list), BorderLayout.CENTER);

    info.setEditable(false);
    info.setFont(UiTheme.MONO);
    add(new JScrollPane(info), BorderLayout.SOUTH);

    listBtn.addActionListener(e -> listByDate());
    checkBtn.addActionListener(e -> checkAvailability());
    reserveBtn.addActionListener(e -> reserve());
    cancelBtn.addActionListener(e -> {
      int idx = list.getSelectedIndex();
      if (idx < 0 || idx >= shown.size()) {
        message("Select a reservation first.");
        return;
      }
      try {
        reservations.cancel(shown.get(idx).getId());
        message("Reservation cancelled.");
        listByDate();
      } catch (IllegalArgumentException | IllegalStateException ex) {
        message("Error: " + ex.getMessage());
      }
    });
    listByDate();
  }

  private void listByDate() {
    try {
      LocalDate date = LocalDate.parse(dateField.getText().trim(), DATE_FMT);
      shown.clear();
      shown.addAll(reservations.listByDate(date));
      listModel.clear();
      for (Reservation r : shown) {
        listModel.addElement(r.getDateTime().format(DATETIME_FMT) + "  " + r.getGuestName()
            + " (party " + r.getPartySize() + ", table " + r.getTableNumber()
            + ", id " + shortId(r.getId()) + ")");
      }
      message(shown.isEmpty() ? "(no reservations on " + date + ")" : shown.size() + " found.");
    } catch (DateTimeParseException ex) {
      message("Bad date. Use yyyy-MM-dd.");
    } catch (IllegalArgumentException | IllegalStateException ex) {
      message("Error: " + ex.getMessage());
    }
  }

  private void checkAvailability() {
    try {
      LocalDateTime when = LocalDateTime.parse(whenField.getText().trim(), DATETIME_FMT);
      int party = (Integer) partySpinner.getValue();
      List<Table> options = tables.getAvailableTables(when, party);
      tableBox.removeAllItems();
      for (Table t : options) {
        tableBox.addItem(String.valueOf(t.getTableNumber()));
      }
      message(options.isEmpty() ? "No tables fit that party at that time."
          : options.size() + " table(s) available (best fit first).");
    } catch (DateTimeParseException ex) {
      message("Bad date/time. Use yyyy-MM-dd HH:mm.");
    } catch (IllegalArgumentException | IllegalStateException ex) {
      message("Error: " + ex.getMessage());
    }
  }

  private void reserve() {
    try {
      LocalDateTime when = LocalDateTime.parse(whenField.getText().trim(), DATETIME_FMT);
      Object sel = tableBox.getSelectedItem();
      if (sel == null) {
        message("Check availability first, then pick a table.");
        return;
      }
      Reservation created = reservations.reserve(guestField.getText().trim(),
          phoneField.getText().trim(), (Integer) partySpinner.getValue(),
          when, Integer.parseInt(sel.toString()));
      message("Reserved table " + created.getTableNumber() + " for "
          + created.getGuestName() + " (id " + shortId(created.getId()) + ").");
      listByDate();
    } catch (DateTimeParseException ex) {
      message("Bad date/time. Use yyyy-MM-dd HH:mm.");
    } catch (IllegalArgumentException | IllegalStateException ex) {
      message("Error: " + ex.getMessage());
    }
  }

  private void message(String text) {
    info.setText(text);
    if (text.startsWith("Error") || text.startsWith("Bad") || text.startsWith("No ")) {
      JOptionPane.showMessageDialog(this, text, "Reservations",
          JOptionPane.WARNING_MESSAGE);
    }
  }

  private static String shortId(String id) {
    return id.length() <= 8 ? id : id.substring(0, 8);
  }
}
