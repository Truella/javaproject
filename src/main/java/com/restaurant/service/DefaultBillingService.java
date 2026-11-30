package com.restaurant.service;

import com.restaurant.billing.DiscountRule;
import com.restaurant.billing.Money;
import com.restaurant.billing.ServiceChargePolicy;
import com.restaurant.billing.TaxPolicy;
import com.restaurant.exception.OrderNotFoundException;
import com.restaurant.model.Bill;
import com.restaurant.model.Order;
import com.restaurant.repository.OrderRepository;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Stream A (A5). Rebuilds the bill live on every call by walking
 * {@code Order -> OrderLine -> MenuItem -> MenuCategory}.
 *
 * <p>Math: subtotal = sum(price*qty); discount = sum of rules (capped at subtotal);
 * taxable = subtotal - discount; tax/service apply to taxable; empty (taxable = 0)
 * bills carry no tax or service charge; grand = taxable + tax + service.
 */
public class DefaultBillingService implements BillingService {
  private final OrderRepository orders;
  private final List<DiscountRule> discounts;
  private final TaxPolicy taxPolicy;
  private final ServiceChargePolicy serviceChargePolicy;

  public DefaultBillingService(
      OrderRepository orders,
      List<DiscountRule> discounts,
      TaxPolicy taxPolicy,
      ServiceChargePolicy serviceChargePolicy) {
    this.orders = Objects.requireNonNull(orders, "orders");
    this.discounts = List.copyOf(Objects.requireNonNull(discounts, "discounts"));
    this.taxPolicy = Objects.requireNonNull(taxPolicy, "taxPolicy");
    this.serviceChargePolicy = Objects.requireNonNull(serviceChargePolicy, "serviceChargePolicy");
  }

  @Override
  public Bill generateBill(String orderId) {
    Objects.requireNonNull(orderId, "orderId");
    Order order =
        orders.findById(orderId).orElseThrow(() -> new OrderNotFoundException(orderId));

    Map<String, BigDecimal> byCategory = new HashMap<>();
    BigDecimal subtotal = BigDecimal.ZERO;
    for (var line : order.getLines()) {
      BigDecimal lineTotal =
          line.getItem().getPrice().multiply(BigDecimal.valueOf(line.getQuantity()));
      subtotal = subtotal.add(lineTotal);
      String category = line.getItem().getCategory().getName();
      byCategory.merge(category, lineTotal, BigDecimal::add);
    }
    subtotal = Money.rounded(subtotal);
    byCategory.replaceAll((k, v) -> Money.rounded(v));

    BigDecimal discount = BigDecimal.ZERO;
    for (DiscountRule rule : discounts) {
      discount = discount.add(rule.discount(order));
    }
    discount = Money.rounded(discount);
    if (discount.compareTo(subtotal) > 0) {
      discount = subtotal; // never discount more than the subtotal
    }

    BigDecimal taxable = Money.rounded(subtotal.subtract(discount));
    BigDecimal tax;
    BigDecimal service;
    if (taxable.compareTo(BigDecimal.ZERO) <= 0) {
      tax = Money.ZERO;
      service = Money.ZERO;
    } else {
      tax = Money.rounded(taxPolicy.tax(taxable));
      service = Money.rounded(serviceChargePolicy.charge(taxable));
    }
    BigDecimal grand = Money.rounded(taxable.add(tax).add(service));
    return new Bill(
        order.getId(), order.getTableNumber(), byCategory, subtotal, discount, tax, service, grand);
  }
}
