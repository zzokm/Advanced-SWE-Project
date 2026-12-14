package com.paylink.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** ADR-005: role checks on support and admin endpoints, using a probe controller. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(RoleCheckInterceptorTest.ProbeController.class)
class RoleCheckInterceptorTest {

    @Autowired MockMvc mvc;

    @Test
    @DisplayName("Missing actor headers on a protected endpoint return 401")
    void missingHeadersReturn401() throws Exception {
        mvc.perform(get("/probe/support"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
        assertThat(ActorContext.current()).isEmpty();
    }

    @Test
    @DisplayName("An unknown role value returns 401")
    void unknownRoleReturns401() throws Exception {
        mvc.perform(
                        get("/probe/support")
                                .header(RoleCheckInterceptor.ACTOR_ID_HEADER, "someone")
                                .header(RoleCheckInterceptor.ACTOR_ROLE_HEADER, "BOSS"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("A customer calling a support endpoint gets 403")
    void wrongRoleReturns403() throws Exception {
        mvc.perform(
                        get("/probe/support")
                                .header(RoleCheckInterceptor.ACTOR_ID_HEADER, "customer-1")
                                .header(RoleCheckInterceptor.ACTOR_ROLE_HEADER, "CUSTOMER"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }

    @Test
    @DisplayName("Support is allowed, the actor is visible to the handler and cleared afterwards")
    void allowedRoleReachesHandlerWithActor() throws Exception {
        mvc.perform(
                        get("/probe/support")
                                .header(RoleCheckInterceptor.ACTOR_ID_HEADER, "support-7")
                                .header(RoleCheckInterceptor.ACTOR_ROLE_HEADER, "support"))
                .andExpect(status().isOk())
                .andExpect(content().string("support-7:SUPPORT"));
        assertThat(ActorContext.current()).isEmpty();
    }

    @Test
    @DisplayName("An admin-only endpoint refuses support")
    void adminOnlyRefusesSupport() throws Exception {
        mvc.perform(
                        get("/probe/admin")
                                .header(RoleCheckInterceptor.ACTOR_ID_HEADER, "support-7")
                                .header(RoleCheckInterceptor.ACTOR_ROLE_HEADER, "SUPPORT"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("An admin-only endpoint accepts admin")
    void adminOnlyAcceptsAdmin() throws Exception {
        mvc.perform(
                        get("/probe/admin")
                                .header(RoleCheckInterceptor.ACTOR_ID_HEADER, "admin-1")
                                .header(RoleCheckInterceptor.ACTOR_ROLE_HEADER, "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(content().string("admin-1:ADMIN"));
    }

    @Test
    @DisplayName("An endpoint without @RequiresRole stays open")
    void unprotectedEndpointNeedsNoHeaders() throws Exception {
        mvc.perform(get("/probe/open")).andExpect(status().isOk());
    }

    @RestController
    @RequestMapping("/probe")
    static class ProbeController {

        @RequiresRole({Role.SUPPORT, Role.ADMIN})
        @GetMapping("/support")
        String support() {
            return describeActor();
        }

        @RequiresRole(Role.ADMIN)
        @GetMapping("/admin")
        String admin() {
            return describeActor();
        }

        @GetMapping("/open")
        String open() {
            return "open";
        }

        private static String describeActor() {
            return ActorContext.current().map(a -> a.id() + ":" + a.role()).orElse("none");
        }
    }
}
