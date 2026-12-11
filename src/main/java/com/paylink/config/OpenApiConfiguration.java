package com.paylink.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** OpenAPI document served at /v3/api-docs, browsable at /swagger-ui.html. */
@Configuration
public class OpenApiConfiguration {

    @Bean
    public OpenAPI payLinkOpenApi() {
        return new OpenAPI()
                .info(
                        new Info()
                                .title("PayLink API")
                                .version("v1")
                                .description(
                                        "Bill payment and wallet backend. Money is EGP with two"
                                                + " decimals. Payment state follows the project"
                                                + " brief section 2.5."));
    }
}
