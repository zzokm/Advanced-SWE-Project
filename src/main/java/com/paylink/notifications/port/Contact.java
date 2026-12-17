package com.paylink.notifications.port;

/** How to reach a customer. A null phone or email means that channel is skipped. */
public record Contact(String phone, String email) {}
