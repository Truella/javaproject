package com.restaurant.service;

import com.restaurant.model.Bill;

/** Phase 0 contract. Implementation: Stream A. */
public interface BillingService {
  Bill generateBill(String orderId);
}
