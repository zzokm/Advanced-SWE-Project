package com.paylink.support.service;

import java.util.UUID;

/** Status of a customer account after a block or unblock: BLOCKED or ACTIVE. */
public record AccountStatusView(UUID customerId, String status) {}
