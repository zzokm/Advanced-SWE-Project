package com.paylink.notifications.config;

import com.paylink.notifications.domain.NotificationChannel;
import com.paylink.notifications.port.NotificationProviderPort;
import com.paylink.notifications.provider.LoggingNotificationProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Notification settings and the stub providers used until real ones exist. */
@Configuration
@EnableConfigurationProperties(NotificationProperties.class)
public class NotificationsConfiguration {

    @Bean
    NotificationProviderPort smsProvider(NotificationProperties properties) {
        return stub(NotificationChannel.SMS, properties);
    }

    @Bean
    NotificationProviderPort emailProvider(NotificationProperties properties) {
        return stub(NotificationChannel.EMAIL, properties);
    }

    @Bean
    NotificationProviderPort pushProvider(NotificationProperties properties) {
        return stub(NotificationChannel.PUSH, properties);
    }

    private static NotificationProviderPort stub(
            NotificationChannel channel, NotificationProperties properties) {
        return new LoggingNotificationProvider(
                channel, properties.stubFailingChannels().contains(channel));
    }
}
