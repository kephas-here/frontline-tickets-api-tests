package com.amalitech.frontline.support;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** The claim fields the contract promises. Fields added later are ignored. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Claim(
    long id,
    long eventId,
    long ticketTypeId,
    String buyerName,
    String buyerEmail,
    String outcome,
    String createdAt,
    String cancelledAt) {}
