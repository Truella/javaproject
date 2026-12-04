package com.restaurant.ui;

import com.restaurant.model.MenuCategory;
import com.restaurant.model.MenuItem;
import com.restaurant.service.MenuService;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/**
 * Menu editor. Talks to {@link MenuService} only.
 */
public class MenuPanel extends JPanel {
  private final transient MenuService menus;
  private final DefaultComboBoxModel<String> categoryNames = new DefaultComboBoxModel<>();
  private final JComboBox<String> categoryBox = new JComboBox<>(categoryNames);
  private final List<MenuCategory> categories = new ArrayList<>();
  private final DefaultListModel<String> itemModel = new DefaultListModel<>();
  private final List<MenuItem> shownItems = new ArrayList<>();
  private final JTextArea view = new JTextArea(8, 40);

  public MenuPanel(MenuService menus) {
    super(new BorderLayout());
    this.menus = menus;
    setBorder(UiTheme.panelPadding());

    JTextField categoryField = new JTextField(12);
    JTextField itemName = new JTextField(12);
    JTextField itemPrice = new JTextField(7);
    JButton addCategory = new JButton("Add category");
    JButton addItem = new JButton("Add item");
    JButton removeItem = new JButton("Remove selected");
    JButton refresh = new JButton("Refresh");

    JPanel row0 = new JPanel(new FlowLayout(FlowLayout.LEFT));
    row0.add(new JLabel("New category:"));
    row0.add(categoryField);
    row0.add(addCategory);
    JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT));
    row1.add(new JLabel("Category:"));
    row1.add(categoryBox);
    row1.add(itemName);
    itemName.setToolTipText("Item name");
    row1.add(itemPrice);
    itemPrice.setToolTipText("Price, e.g. 9.50");
    row1.add(addItem);
    row1.add(removeItem);
    row1.add(refresh);
    JPanel north = new JPanel(new BorderLayout());
    north.add(row0, BorderLayout.NORTH);
    north.add(row1, BorderLayout.SOUTH);
    add(north, BorderLayout.NORTH);

    JList<String> items = new JList<>(itemModel);
    view.setEditable(false);
    view.setFont(UiTheme.MONO);
    JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT,
        new JScrollPane(items), new JScrollPane(view));
    split.setResizeWeight(0.5);
    add(split, BorderLayout.CENTER);

    categoryBox.addActionListener(e -> renderItems());
    refresh.addActionListener(e -> reload());
    addCategory.addActionListener(e -> {
      try {
        menus.addCategory(categoryField.getText().trim());
        categoryField.setText("");
        reload();
      } catch (IllegalArgumentException ex) {
        error(ex.getMessage());
      }
    });
    addItem.addActionListener(e -> {
      try {
        int idx = categoryBox.getSelectedIndex();
        if (idx < 0 || idx >= categories.size()) {
          error("Pick a category first.");
          return;
        }
        menus.addItem(categories.get(idx).getId(), itemName.getText().trim(),
            new BigDecimal(itemPrice.getText().trim()));
        itemName.setText("");
        itemPrice.setText("");
        reload();
      } catch (IllegalArgumentException | ArithmeticException ex) {
        error("Bad item: " + ex.getMessage());
      }
    });
    removeItem.addActionListener(e -> {
      int idx = items.getSelectedIndex();
      if (idx < 0 || idx >= shownItems.size()) {
        error("Select an item first.");
        return;
      }
      try {
        menus.removeItem(shownItems.get(idx).getId());
        reload();
      } catch (IllegalArgumentException ex) {
        error(ex.getMessage());
      }
    });
    reload();
  }

  public final void reload() {
    try {
      categories.clear();
      categories.addAll(menus.getCategories());
      categories.sort(Comparator.comparing(MenuCategory::getName));
      categoryNames.removeAllElements();
      for (MenuCategory c : categories) {
        categoryNames.addElement(c.getName());
      }
      StringBuilder out = new StringBuilder();
      for (MenuCategory c : categories) {
        out.append("[").append(c.getName()).append("]\n");
        List<MenuItem> sorted = new ArrayList<>(c.getItems());
        sorted.sort(Comparator.comparing(MenuItem::getName));
        for (MenuItem i : sorted) {
          out.append("  ").append(i.getName()).append("  ")
              .append(i.getPrice().toPlainString()).append("\n");
        }
      }
      view.setText(out.length() == 0 ? "(menu is empty)" : out.toString());
      renderItems();
    } catch (IllegalArgumentException | IllegalStateException ex) {
      error(ex.getMessage());
    }
  }

  private void renderItems() {
    itemModel.clear();
    shownItems.clear();
    int idx = categoryBox.getSelectedIndex();
    List<MenuItem> all = new ArrayList<>();
    for (MenuCategory c : categories) {
      all.addAll(c.getItems());
    }
    all.sort(Comparator.comparing((MenuItem i) -> i.getCategory().getName())
        .thenComparing(MenuItem::getName));
    if (idx >= 0 && idx < categories.size()) {
      String want = categories.get(idx).getId();
      all.removeIf(i -> !i.getCategory().getId().equals(want));
    }
    shownItems.addAll(all);
    for (MenuItem i : all) {
      itemModel.addElement("[" + i.getCategory().getName() + "] " + i.getName()
          + "  " + i.getPrice().toPlainString());
    }
  }

  private void error(String text) {
    JOptionPane.showMessageDialog(this, text, "Menu", JOptionPane.ERROR_MESSAGE);
  }
}
