package main.example.hisba_main.common.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI hisbaOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Hisba Main API")
                        .description("Sites, brands, products and price history collected by hisba-crawler")
                        .version("v1"));
    }
}
