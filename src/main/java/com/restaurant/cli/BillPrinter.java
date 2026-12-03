package com.restaurant.cli;

import com.restaurant.model.Bill;
import com.restaurant.model.Order;
import com.restaurant.model.OrderLine;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Formatted bill printout. Owner: Stream D (D5). Pure formatting over service
 * results — no business logic, no repositories, no model mutation.
 */
public final class BillPrinter {
  private BillPrinter() {
  }

  /** Itemised bill: lines grouped by category, then discount / tax / service / total. */
  public static String format(Order order, Bill bill) {
    StringBuilder out = new StringBuilder();
    String rule = "-".repeat(48);
    out.append("Bill for table ").append(order.getTableNumber())
        .append("  (order ").append(shortId(order.getId())).append(")\n");
    out.append(rule).append('\n');

    List<OrderLine> lines = new ArrayList<>(order.getLines());
    lines.sort(Comparator.comparing((OrderLine l) -> l.getItem().getCategory().getName())
        .thenComparing(l -> l.getItem().getName()));
    String currentCategory = null;
    for (OrderLine line : lines) {
      String category = line.getItem().getCategory().getName();
      if (!category.equals(currentCategory)) {
        currentCategory = category;
        out.append("[").append(category).append("]\n");
      }
      BigDecimal total = line.getItem().getPrice()
          .multiply(BigDecimal.valueOf(line.getQuantity()));
      out.append(String.format("  %-24s %2d x %6s = %7s",
          trim(line.getItem().getName(), 24),
          line.getQuantity(),
          line.getItem().getPrice().toPlainString(),
          total.toPlainString()));
      if (!line.getNote().isBlank()) {
        out.append("  (").append(line.getNote().trim()).append(")");
      }
      out.append('\n');
    }
    out.append(rule).append('\n');
    for (var entry : bill.getSubtotalByCategory().entrySet()) {
      out.append(String.format("  %-30s %7s%n",
          "Subtotal (" + entry.getKey() + ")", entry.getValue().toPlainString()));
    }
    out.append(String.format("  %-30s %7s%n", "Subtotal", bill.getSubtotal().toPlainString()));
    out.append(String.format("  %-30s %7s%n", "Discount", "-" + bill.getDiscountTotal()));
    out.append(String.format("  %-30s %7s%n", "Tax", bill.getTaxTotal().toPlainString()));
    out.append(String.format("  %-30s %7s%n", "Service charge",
        bill.getServiceCharge().toPlainString()));
    out.append(String.format("  %-30s %7s%n", "TOTAL", bill.getGrandTotal().toPlainString()));
    return out.toString();
  }

  private static String shortId(String id) {
    return id.length() <= 8 ? id : id.substring(0, 8);
  }

  private static String trim(String text, int max) {
    return text.length() <= max ? text : text.substring(0, max - 1) + "~";
  }
}
