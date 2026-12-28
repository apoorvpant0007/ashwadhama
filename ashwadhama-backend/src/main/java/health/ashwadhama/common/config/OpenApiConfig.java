package health.ashwadhama.common.config;

import io.swagger.v3.oas.models.*;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.*;
import org.springframework.context.annotation.*;

@Configuration
public class OpenApiConfig {
    @Bean
    OpenAPI docs() {
        var scheme = new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT");
        return new OpenAPI().info(new Info().title("Ashwadhama API").version("1.0")
            .description("Register or log in, then paste the accessToken in Authorize. "
                + "All family data is scoped to the authenticated profile. Results are informational only."))
            .components(new Components().addSecuritySchemes("bearerAuth",scheme))
            .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}
