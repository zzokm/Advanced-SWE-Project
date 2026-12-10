package com.paylink.accounts.service;

public class TopUpDeclinedException extends RuntimeException {

    public TopUpDeclinedException() {
        super("The card payment was declined. The wallet was not credited.");
    }
}
