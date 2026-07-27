package io.github.javaagentmemory.server;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class OpenApiConfiguration {

    @Bean
    OpenAPI memoryOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Java Agent Memory API")
                .version("0.1.0")
                .description("""
                        Store, reconcile, search, explain, and audit memories for AI agents.
                        Embedded mode needs no external services; distributed mode uses Redis and Milvus.
                        """)
                .contact(new Contact().name("Java Agent Memory contributors"))
                .license(new License()
                        .name("Apache License 2.0")
                        .url("https://www.apache.org/licenses/LICENSE-2.0")));
    }
}
