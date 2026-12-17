package com.paylink.notifications.service;

import com.paylink.notifications.domain.NotificationChannel;
import com.paylink.notifications.port.NotificationDeliveryException;
import com.paylink.notifications.port.NotificationProviderPort;

/** Test provider with a scripted behaviour: succeed, fail a number of times, always fail or crash. */
class ScriptedProvider implements NotificationProviderPort {

    private final NotificationChannel channel;
    private final int failuresBeforeSuccess;
    private final boolean crash;
    private int calls;

    private ScriptedProvider(NotificationChannel channel, int failuresBeforeSuccess, boolean crash) {
        this.channel = channel;
        this.failuresBeforeSuccess = failuresBeforeSuccess;
        this.crash = crash;
    }

    static ScriptedProvider succeeding(NotificationChannel channel) {
        return new ScriptedProvider(channel, 0, false);
    }

    static ScriptedProvider failingTimes(NotificationChannel channel, int times) {
        return new ScriptedProvider(channel, times, false);
    }

    static ScriptedProvider alwaysFailing(NotificationChannel channel) {
        return new ScriptedProvider(channel, Integer.MAX_VALUE, false);
    }

    static ScriptedProvider crashing(NotificationChannel channel) {
        return new ScriptedProvider(channel, 0, true);
    }

    int calls() {
        return calls;
    }

    @Override
    public NotificationChannel channel() {
        return channel;
    }

    @Override
    public void send(String recipient, String body) throws NotificationDeliveryException {
        calls++;
        if (crash) {
            throw new IllegalStateException("provider crashed");
        }
        if (calls <= failuresBeforeSuccess) {
            throw new NotificationDeliveryException("provider down");
        }
    }
}
