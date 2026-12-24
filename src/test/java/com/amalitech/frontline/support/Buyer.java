package com.amalitech.frontline.support;

public record Buyer(String buyerName, String buyerEmail) {

  public static final Buyer AMA = new Buyer("Ama Mensah", "ama@example.com");
  public static final Buyer KOFI = new Buyer("Kofi Boateng", "kofi@example.com");
}
