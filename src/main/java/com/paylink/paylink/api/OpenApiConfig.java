package com.paylink.paylink.api;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI payLinkOpenApi() {
        return new OpenAPI().info(new Info()
                .title("PayLink API")
                .version("v1")
                .description("Accounts, wallets and ledger."));
    }
}
