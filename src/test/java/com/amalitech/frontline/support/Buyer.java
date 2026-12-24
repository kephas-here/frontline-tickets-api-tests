package com.amalitech.frontline.support;

import java.util.Locale;

public record Buyer(String buyerName, String buyerEmail) {

  public static final Buyer AMA = new Buyer("Ama Mensah", "ama@example.com");
  public static final Buyer KOFI = new Buyer("Kofi Boateng", "kofi@example.com");

  /** The API stores and returns emails in lower case. */
  public Buyer asStored() {
    return new Buyer(buyerName, buyerEmail.toLowerCase(Locale.ROOT));
  }
}
