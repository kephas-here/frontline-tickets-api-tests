package com.amalitech.frontline.support;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Identifies a ticket type that is on sale. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TicketType(long id, long eventId) {}
