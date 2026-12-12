package com.paylink.biller.catalog.admin;

import java.util.UUID;

public record ServiceAdminView(
        UUID id, UUID billerId, String name, String serviceType, String minimumAmount, String maximumAmount,
        boolean active) {}
