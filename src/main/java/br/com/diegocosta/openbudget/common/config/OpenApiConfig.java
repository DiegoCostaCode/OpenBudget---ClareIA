package br.com.diegocosta.openbudget.common.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.tags.Tag;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    public static final String COOKIE_AUTH = "cookieAuth";

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("OpenBudget (ClareIA) API")
                        .version("1.0.0")
                        .description("""
                                ### Personal Budget & Cash Flow Forecast API
                                
                                OpenBudget is a personal finance ecosystem focused on:
                                - **Cash Flow Forecasting**: Project daily balances and monthly liquidity over a 12-month window.
                                - **Automated Recurrences**: Materialize repeating income and expenses automatically.
                                - **Multi-tenant Privacy**: Complete logical data isolation per authenticated user.
                                
                                #### Authentication Workflow:
                                1. Register a new user at `POST /users/` or use an existing account.
                                2. Call `POST /auth/` with your credentials to authenticate.
                                3. The server sets an `HttpOnly` session cookie named `acessToken`.
                                4. Subsequent requests in browsers/clients supporting cookies will automatically include authentication.
                                """)
                        .contact(new Contact()
                                .name("Diego Costa")
                                .url("https://github.com/DiegoCostaCode/OpenBudget---ClareIA")))
                .tags(List.of(
                        new Tag().name("Health").description("Endpoints for monitoring application availability and database connectivity"),
                        new Tag().name("Authentication").description("Endpoints for user login, authentication verification, and session state"),
                        new Tag().name("Users").description("User registration and account lifecycle management"),
                        new Tag().name("Categories").description("User-defined financial categories for organizing transactions and recurrences"),
                        new Tag().name("Transactions").description("Single financial operations (income and expenses) and cash flow balance projection"),
                        new Tag().name("Recurrences").description("Recurring payment schedules with automatic transaction generation"),
                        new Tag().name("Savings").description("Monthly financial closings, savings statement, and accumulated wealth reserve")
                ))
                .components(new Components()
                        .addSecuritySchemes(COOKIE_AUTH, new SecurityScheme()
                                .name("acessToken")
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.COOKIE)
                                .description("JWT token issued upon login and stored in the 'acessToken' HttpOnly cookie.")))
                .addSecurityItem(new SecurityRequirement().addList(COOKIE_AUTH));
    }
}
