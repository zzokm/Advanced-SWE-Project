package com.paylink.payment;

import com.paylink.accounts.api.WalletOperations;
import com.paylink.payment.port.BillerGatewayPort;
import com.paylink.payment.port.FeeCalculationPort;
import com.paylink.payment.port.FraudCheckPort;
import com.paylink.payment.port.PaymentRepositoryPort;
import com.paylink.payment.service.PaymentService;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Wires the payment service to its persistence adapter, wallet and outbound ports. */
@Configuration
@EnableScheduling
public class PaymentConfiguration {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public PaymentService paymentService(
            PaymentRepositoryPort payments,
            WalletOperations wallet,
            FraudCheckPort fraud,
            FeeCalculationPort fees,
            BillerGatewayPort billerGateway,
            Clock clock) {
        return new PaymentService(payments, wallet, fraud, fees, billerGateway, clock);
    }
}
