package com.amalitech.frontline.support;

public final class ApiPaths {

  public static final String EVENTS = "/api/events";
  public static final String EVENT = EVENTS + "/{eventId}";
  public static final String TICKET_TYPES = EVENT + "/ticket-types";
  public static final String TICKET_TYPE = TICKET_TYPES + "/{ticketTypeId}";
  public static final String CLAIMS = TICKET_TYPE + "/claims";
  public static final String CLAIM = CLAIMS + "/{claimId}";
  public static final String CANCEL_CLAIM = CLAIM + "/cancel";

  private ApiPaths() {}
}
