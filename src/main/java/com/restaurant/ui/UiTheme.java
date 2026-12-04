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
  public static final Font HEADER = new Font(Font.SANS_SERIF, Font.BOLD, 18);
  public static final Font MONO = new Font(Font.MONOSPACED, Font.PLAIN, 12);
  public static final Font TILE = new Font(Font.SANS_SERIF, Font.BOLD, 13);

  public static final int PAD = 10;
  public static final int TILE_HGAP = 8;
  public static final int TILE_VGAP = 8;

  public static Border panelPadding() {
    return BorderFactory.createEmptyBorder(PAD, PAD, PAD, PAD);
  }

  /** Soft tint of a status colour for tile backgrounds. */
  public static Color statusTint(String status) {
    Color base = statusColor(status);
    return new Color((base.getRed() + 255 * 3) / 4,
        (base.getGreen() + 255 * 3) / 4, (base.getBlue() + 255 * 3) / 4);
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
