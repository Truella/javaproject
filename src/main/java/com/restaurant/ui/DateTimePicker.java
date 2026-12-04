package com.restaurant.ui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Calendar;
import java.util.Date;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerDateModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

/**
 * Date (+ optional time) picker built from pure Swing — no extra dependencies.
 * A spinner for keyboard entry plus a calendar popup for mouse users.
 * Only produces values; all validation stays in the service layer.
 */
public class DateTimePicker extends JPanel {
  private final JSpinner dateSpinner;
  private final JSpinner hourSpinner;
  private final JSpinner minuteSpinner;
  private final boolean withTime;

  public DateTimePicker(boolean withTime) {
    super(new FlowLayout(FlowLayout.LEFT, 4, 0));
    this.withTime = withTime;
    dateSpinner = new JSpinner(new SpinnerDateModel());
    dateSpinner.setEditor(new JSpinner.DateEditor(dateSpinner, "yyyy-MM-dd"));
    add(dateSpinner);
    JButton calendarBtn = new JButton("\u2026");
    calendarBtn.setToolTipText("Pick a date from the calendar");
    calendarBtn.addActionListener(e -> showCalendar());
    add(calendarBtn);
    if (withTime) {
      Calendar now = Calendar.getInstance();
      hourSpinner = new JSpinner(
          new SpinnerNumberModel(now.get(Calendar.HOUR_OF_DAY), 0, 23, 1));
      minuteSpinner = new JSpinner(
          new SpinnerNumberModel(now.get(Calendar.MINUTE), 0, 59, 1));
      hourSpinner.setEditor(new JSpinner.NumberEditor(hourSpinner, "00"));
      minuteSpinner.setEditor(new JSpinner.NumberEditor(minuteSpinner, "00"));
      add(new JLabel("at"));
      add(hourSpinner);
      add(new JLabel(":"));
      add(minuteSpinner);
    } else {
      hourSpinner = null;
      minuteSpinner = null;
    }
  }

  public LocalDate getLocalDate() {
    Date value = (Date) dateSpinner.getValue();
    return value.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
  }

  public LocalDateTime getDateTime() {
    LocalDate date = getLocalDate();
    if (!withTime) {
      return date.atStartOfDay();
    }
    return date.atTime((Integer) hourSpinner.getValue(), (Integer) minuteSpinner.getValue());
  }

  public void setDateTime(LocalDateTime dateTime) {
    Date asDate = Date.from(dateTime.atZone(ZoneId.systemDefault()).toInstant());
    dateSpinner.setValue(asDate);
    if (withTime) {
      hourSpinner.setValue(dateTime.getHour());
      minuteSpinner.setValue(dateTime.getMinute());
    }
  }

  private void showCalendar() {
    java.awt.Window owner = SwingUtilities.getWindowAncestor(this);
    JDialog dialog = new JDialog(owner, "Pick a date",
        java.awt.Dialog.ModalityType.APPLICATION_MODAL);
    dialog.setLayout(new BorderLayout(UiTheme.PAD, UiTheme.PAD));

    LocalDate selected = getLocalDate();
    YearMonth[] shown = {YearMonth.from(selected)};
    JLabel monthLabel = new JLabel("", SwingConstants.CENTER);
    monthLabel.setFont(UiTheme.TITLE);
    JPanel grid = new JPanel(new GridLayout(0, 7, 2, 2));

    Runnable rebuild = () -> {
      YearMonth ym = shown[0];
      monthLabel.setText(ym.getMonth().name().charAt(0)
          + ym.getMonth().name().substring(1).toLowerCase() + " " + ym.getYear());
      grid.removeAll();
      for (String day : new String[]{"Su", "Mo", "Tu", "We", "Th", "Fr", "Sa"}) {
        grid.add(new JLabel(day, SwingConstants.CENTER));
      }
      int offset = ym.atDay(1).getDayOfWeek().getValue() % 7;
      for (int i = 0; i < offset; i++) {
        grid.add(new JLabel(""));
      }
      LocalDate today = LocalDate.now();
      for (int day = 1; day <= ym.lengthOfMonth(); day++) {
        LocalDate cell = ym.atDay(day);
        JButton btn = new JButton(String.valueOf(day));
        btn.setFocusable(false);
        if (cell.equals(today)) {
          btn.setBorder(javax.swing.BorderFactory.createLineBorder(
              UiTheme.AVAILABLE, 2));
        }
        if (cell.equals(selected)) {
          btn.setBackground(UiTheme.statusTint("AVAILABLE"));
        }
        btn.addActionListener(e -> {
          Calendar keep = Calendar.getInstance();
          keep.setTime((Date) dateSpinner.getValue());
          keep.set(cell.getYear(), cell.getMonthValue() - 1, cell.getDayOfMonth());
          dateSpinner.setValue(keep.getTime());
          dialog.dispose();
        });
        grid.add(btn);
      }
      grid.revalidate();
      grid.repaint();
      dialog.pack();
    };

    JButton prev = new JButton("<");
    prev.addActionListener(e -> {
      shown[0] = shown[0].minusMonths(1);
      rebuild.run();
    });
    JButton todayBtn = new JButton("Today");
    todayBtn.addActionListener(e -> {
      setDateTime(LocalDateTime.now());
      dialog.dispose();
    });
    JButton next = new JButton(">");
    next.addActionListener(e -> {
      shown[0] = shown[0].plusMonths(1);
      rebuild.run();
    });
    JPanel nav = new JPanel(new BorderLayout());
    nav.add(prev, BorderLayout.WEST);
    nav.add(monthLabel, BorderLayout.CENTER);
    JPanel east = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
    east.add(todayBtn);
    east.add(next);
    nav.add(east, BorderLayout.EAST);

    dialog.add(nav, BorderLayout.NORTH);
    dialog.add(grid, BorderLayout.CENTER);
    dialog.setLocationRelativeTo(this);
    rebuild.run();
    dialog.setVisible(true);
  }
}
