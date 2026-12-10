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
        when(catalog.listActive()).thenReturn(List.of(new BillerSummary("ELECTROCO", "ElectroCo", "REST_JSON", true,
                new java.util.ArrayList<>())));
        mvc.perform(get("/api/v1/billers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("ELECTROCO"));
    }
}
