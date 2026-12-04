package com.restaurant.ui;

import java.awt.Color;
import java.awt.Font;
import javax.swing.BorderFactory;
import javax.swing.border.Border;

/** Shared styling. Owner: Stream D (Phase 2, ex member B theme task). No business logic. */
public final class UiTheme {
  private UiTheme() {}

  public static final Color AVAILABLE = new Color(0x2E7D32);
  public static final Color RESERVED = new Color(0xEF6C00);
  public static final Color OCCUPIED = new Color(0xC62828);
  public static final Color BACKGROUND = new Color(0xFAFAFA);

  public static final Font TITLE = new Font(Font.SANS_SERIF, Font.BOLD, 14);
  public static final Font MONO = new Font(Font.MONOSPACED, Font.PLAIN, 12);

  public static Border panelPadding() {
    return BorderFactory.createEmptyBorder(10, 10, 10, 10);
  }

  public static Color statusColor(String status) {
    return switch (status) {
      case "AVAILABLE" -> AVAILABLE;
      case "RESERVED" -> RESERVED;
      case "OCCUPIED" -> OCCUPIED;
      default -> Color.DARK_GRAY;
    };
  }
}
