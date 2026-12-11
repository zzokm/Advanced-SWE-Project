package com.paylink.payment.service;

/** The amounts break a section 2.6 limit, so no payment is offered. Answered with 422. */
public class BillInquiryRejectedException extends RuntimeException {

    public BillInquiryRejectedException(String reason) {
        super(reason);
    }
}
