package com.paylink.biller.catalog.admin;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(BillerAdminController.class)
@Import(BillerAdminExceptionHandler.class)
class BillerAdminControllerTest {

    @Autowired private MockMvc mvc;
    @MockBean private BillerAdministrationService administration;

    @Test
    void createsBillerAndCarriesAdminAuditContext() throws Exception {
        UUID id = UUID.randomUUID();
        when(administration.createBiller(any(), eq("admin-1"), eq("New partner")))
                .thenReturn(new BillerAdminView(id, "AQUACO", "AquaCo", "SOAP_XML", true));

        mvc.perform(post("/api/v1/admin/billers")
                        .header("X-Admin-Id", "admin-1")
                        .header("X-Reason", "New partner")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"AQUACO","name":"AquaCo","protocol":"SOAP_XML"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.code").value("AQUACO"));

        verify(administration).createBiller(any(), eq("admin-1"), eq("New partner"));
    }

    @Test
    void rejectsMalformedBillerRequest() throws Exception {
        mvc.perform(post("/api/v1/admin/billers")
                        .header("X-Admin-Id", "admin-1")
                        .header("X-Reason", "New partner")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"bad code!","name":"","protocol":"REST_JSON"}
                                """))
                .andExpect(status().isBadRequest());
    }
}
