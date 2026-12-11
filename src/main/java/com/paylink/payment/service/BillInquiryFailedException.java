package com.paylink.payment.service;

/** The biller could not answer the inquiry. Answered with 502, never with a fake bill. */
public class BillInquiryFailedException extends RuntimeException {

    public BillInquiryFailedException(String reason) {
        super(reason);
    }
}
