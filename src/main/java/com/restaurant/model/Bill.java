package com.restaurant.model;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Derived snapshot of an {@link Order}'s totals. Never edited directly —
 * Stream A's BillingService rebuilds it on every request.
 */
public class Bill {
  private final String orderId;
  private final int tableNumber;
  private final Map<String, BigDecimal> subtotalByCategory;
  private final BigDecimal subtotal;
  private final BigDecimal discountTotal;
  private final BigDecimal taxTotal;
  private final BigDecimal serviceCharge;
  private final BigDecimal grandTotal;

  public Bill(
      String orderId,
      int tableNumber,
      Map<String, BigDecimal> subtotalByCategory,
      BigDecimal subtotal,
      BigDecimal discountTotal,
      BigDecimal taxTotal,
      BigDecimal serviceCharge,
      BigDecimal grandTotal) {
    this.orderId = Objects.requireNonNull(orderId, "orderId");
    this.tableNumber = tableNumber;
    this.subtotalByCategory =
        Collections.unmodifiableMap(new TreeMap<>(Objects.requireNonNull(subtotalByCategory)));
    this.subtotal = Objects.requireNonNull(subtotal, "subtotal");
    this.discountTotal = Objects.requireNonNull(discountTotal, "discountTotal");
    this.taxTotal = Objects.requireNonNull(taxTotal, "taxTotal");
    this.serviceCharge = Objects.requireNonNull(serviceCharge, "serviceCharge");
    this.grandTotal = Objects.requireNonNull(grandTotal, "grandTotal");
  }

  public String getOrderId() {
    return orderId;
  }

  public int getTableNumber() {
    return tableNumber;
  }

  public Map<String, BigDecimal> getSubtotalByCategory() {
    return subtotalByCategory;
  }

  public BigDecimal getSubtotal() {
    return subtotal;
  }

  public BigDecimal getDiscountTotal() {
    return discountTotal;
  }

  public BigDecimal getTaxTotal() {
    return taxTotal;
  }

  public BigDecimal getServiceCharge() {
    return serviceCharge;
  }

  public BigDecimal getGrandTotal() {
    return grandTotal;
  }
}
