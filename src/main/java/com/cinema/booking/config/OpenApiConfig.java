package com.cinema.booking.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    private static final String BEARER_SCHEME_NAME = "BearerAuth";

    @Bean
    public OpenAPI cinemaBookingOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Cinema Booking API")
                        .version("1.1.0")
                        .description("""
                                Backend RESTful API cho hệ thống bán vé xem phim (Java 21, Spring Boot 3.4+, PostgreSQL, Redis).
                                - Thời gian định dạng ISO-8601 UTC; tiền tệ BIGINT (VND).
                                - Header `Idempotency-Key` được hỗ trợ cho tạo đơn, thanh toán và tự hủy đơn PAID.
                                - Mọi response đều kèm `X-Correlation-Id`.
                                """)
                        .contact(new Contact().name("Cinema Booking Team")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME_NAME))
                .components(new Components()
                        .addSecuritySchemes(
                                BEARER_SCHEME_NAME,
                                new SecurityScheme()
                                        .name(BEARER_SCHEME_NAME)
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")));
    }
}
