package com.amalitech.frontline.support;

import java.math.BigDecimal;

public record TicketTypeRequest(String name, BigDecimal price, int capacity) {

  public static TicketTypeRequest standardWithCapacity(int capacity) {
    return new TicketTypeRequest("Standard", new BigDecimal("25.50"), capacity);
  }
}
