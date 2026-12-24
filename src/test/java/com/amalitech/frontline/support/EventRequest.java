package com.amalitech.frontline.support;

public record EventRequest(String name, String venue, String startsAt) {

  public static final EventRequest QA_NIGHT =
      new EventRequest("QA Night", "Accra Arena", "2027-05-01T18:00:00");
}
