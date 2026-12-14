package com.paylink.biller.catalog.admin;

import java.util.UUID;

public record BillerAdminView(UUID id, String code, String name, String protocol, boolean active) {}
