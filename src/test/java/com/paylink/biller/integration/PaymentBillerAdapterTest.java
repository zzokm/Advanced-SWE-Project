package com.paylink.biller.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.paylink.biller.catalog.BillerCatalogService;
import com.paylink.biller.catalog.BillerCatalogService.BillerServiceDetails;
import com.paylink.biller.catalog.BillerCatalogService.ServiceInputField;
import com.paylink.payment.port.BillerGatewayPort.BillerPaymentStatus;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PaymentBillerAdapterTest {
    private static final UUID BILLER_ID = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final UUID SERVICE_ID = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");

    private BillerCatalogService catalog;
    private BillerGateway gateway;
    private PaymentBillerAdapter adapter;

    @BeforeEach
    void setUp() {
        catalog = mock(BillerCatalogService.class);
        gateway = mock(BillerGateway.class);
        when(gateway.billerCode()).thenReturn("ELECTROCO");
        when(catalog.findActiveService(BILLER_ID, SERVICE_ID)).thenReturn(Optional.of(service()));
        when(catalog.findCodeById(BILLER_ID)).thenReturn(Optional.of("ELECTROCO"));
        adapter = new PaymentBillerAdapter(catalog, new BillerGatewayFactory(List.of(gateway)));
    }

    @Test
    void validatesCatalogFieldsBeforeCallingBiller() {
        assertThatThrownBy(() -> adapter.validatePayment(
                        BILLER_ID, SERVICE_ID, new BigDecimal("350.00"), Map.of("meterNumber", "abc")))
                .isInstanceOf(BillerInputValidationException.class)
                .hasMessage("Enter a valid Meter number.");
        verify(gateway, never()).pay(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.any(), anyMap());
    }

    @Test
    void inquiryMapsLegacyReferenceToTheSingleConfiguredField() {
        when(gateway.inquire(Map.of("meterNumber", "123456")))
                .thenReturn(new BillerGateway.InquiryResult("ELECTROCO", "ELEC-1",
                        new BigDecimal("350.00"), "EGP", "Electricity"));

        var result = adapter.inquire(BILLER_ID, SERVICE_ID, "123456");

        assertThat(result.available()).isTrue();
        assertThat(result.billAmount()).isEqualByComparingTo("350.00");
        verify(gateway).inquire(Map.of("meterNumber", "123456"));
    }

    @Test
    void mapsBillerRefusalToTheStablePaymentPortCode() {
        when(gateway.pay("PAY-1", new BigDecimal("350.00"), Map.of("meterNumber", "123456")))
                .thenReturn(new BillerGateway.PaymentResult("ELECTROCO", "PAY-1",
                        BillerGateway.PaymentStatus.FAILED, "EXT-1", BillerFailureCode.BILLER_REFUSED,
                        BillerFailureCode.BILLER_REFUSED.customerMessage()));

        var result = adapter.submitPayment(BILLER_ID, SERVICE_ID, "PAY-1",
                new BigDecimal("350.00"), Map.of("meterNumber", "123456"));

        assertThat(result.status()).isEqualTo(BillerPaymentStatus.REFUSED);
        assertThat(result.failureCode()).isEqualTo("BILLER_REFUSED");
        assertThat(result.reason()).isEqualTo("The biller declined this payment.");
    }

    @Test
    void statusQueryUsesBillerCodeWithoutResubmittingPayment() {
        when(gateway.queryStatus("PAY-1")).thenReturn(BillerGateway.PaymentStatus.COMPLETED);

        var result = adapter.queryStatus(BILLER_ID, "PAY-1");

        assertThat(result.status()).isEqualTo(BillerPaymentStatus.CONFIRMED);
        verify(gateway).queryStatus("PAY-1");
        verify(gateway, never()).pay(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.any(), anyMap());
    }

    @Test
    void statusQueryMapsAProviderRefusalToTheStableFailureCode() {
        when(gateway.queryStatus("PAY-1")).thenReturn(BillerGateway.PaymentStatus.FAILED);

        var result = adapter.queryStatus(BILLER_ID, "PAY-1");

        assertThat(result.status()).isEqualTo(BillerPaymentStatus.REFUSED);
        assertThat(result.failureCode()).isEqualTo("BILLER_REFUSED");
        assertThat(result.reason()).isEqualTo("The biller declined this payment.");
    }

    private static BillerServiceDetails service() {
        return new BillerServiceDetails(BILLER_ID, "ELECTROCO", SERVICE_ID, "Electricity bill", true,
                new BigDecimal("5.00"), new BigDecimal("10000.00"),
                List.of(new ServiceInputField("meterNumber", "Meter number", true, "[0-9]{6}")));
    }
}
