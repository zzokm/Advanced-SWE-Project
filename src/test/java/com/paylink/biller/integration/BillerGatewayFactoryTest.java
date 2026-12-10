package com.paylink.biller.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

class BillerGatewayFactoryTest {
    @Test
    void resolvesBillerCodesWithoutCaseSensitivity() {
        BillerGateway electroCo = mock(BillerGateway.class);
        when(electroCo.billerCode()).thenReturn("ELECTROCO");
        var factory = new BillerGatewayFactory(java.util.List.of(electroCo));
        assertEquals(electroCo, factory.get("electroco"));
    }

    @Test
    void rejectsUnknownBiller() {
        var factory = new BillerGatewayFactory(java.util.List.of());
        assertThrows(BillerNotFoundException.class, () -> factory.get("UNKNOWN"));
    }
}
