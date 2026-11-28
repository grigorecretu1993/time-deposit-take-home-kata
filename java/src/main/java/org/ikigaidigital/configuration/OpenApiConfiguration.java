package org.ikigaidigital.configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfiguration {

    @Bean
    OpenAPI timeDepositOpenApi() {
        return new OpenAPI().info(new Info()
                .title("XA Bank Time Deposit API")
                .version("1.0")
                .description("Retrieve time deposits and apply one legacy-compatible interest cycle."));
    }
}
