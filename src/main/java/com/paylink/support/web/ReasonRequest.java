package com.paylink.support.web;

/** Body of a block or unblock request. A block needs a reason, an unblock may add one. */
public record ReasonRequest(String reason) {}
