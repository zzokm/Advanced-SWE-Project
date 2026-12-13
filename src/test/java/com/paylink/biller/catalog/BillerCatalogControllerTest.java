package com.paylink.biller.catalog;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(BillerCatalogController.class)
@Import(com.paylink.biller.integration.api.BillerExceptionHandler.class)
class BillerCatalogControllerTest {
    @Autowired MockMvc mvc;
    @MockBean BillerCatalogService catalog;

    @Test
    void listsActiveBillersAtVersionedApiPath() throws Exception {
        var service = new BillerSummary.ServiceSummary(java.util.UUID.randomUUID(), "Electricity bill",
                "ELECTRICITY", "5.00", "10000.00", new java.util.ArrayList<>());
        when(catalog.listActive()).thenReturn(List.of(new BillerSummary(java.util.UUID.randomUUID(),
                "ELECTROCO", "ElectroCo", "REST_JSON", true,
                new java.util.ArrayList<>(List.of(service)))));
        mvc.perform(get("/api/v1/billers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").exists())
                .andExpect(jsonPath("$[0].code").value("ELECTROCO"))
                .andExpect(jsonPath("$[0].services[0].id").exists());
    }
}
