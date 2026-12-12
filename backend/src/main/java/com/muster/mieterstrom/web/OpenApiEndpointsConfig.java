package com.muster.mieterstrom.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.muster.mieterstrom.web.dto.TokenResponse;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.RouterFunctions;
import org.springframework.web.servlet.function.ServerResponse;
import org.yaml.snakeyaml.Yaml;

@Configuration
public class OpenApiEndpointsConfig {

    private static final String OPENAPI_CLASSPATH = "openapi/openapi.yaml";
    private static final MediaType APPLICATION_YAML = MediaType.parseMediaType("application/yaml");

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private interface NonNullMixIn {}

    @Bean
    public JsonMapperBuilderCustomizer tokenResponseNonNullCustomizer() {
        return builder -> builder.addMixIn(TokenResponse.class, NonNullMixIn.class);
    }

    @Bean
    public RouterFunction<ServerResponse> openApiSpecRoutes() throws IOException {
        ClassPathResource resource = new ClassPathResource(OPENAPI_CLASSPATH);
        String yamlContent;
        Object parsedSpec;
        try (InputStream in = resource.getInputStream()) {
            yamlContent = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            parsedSpec = new Yaml().load(yamlContent);
        }

        return RouterFunctions.route()
                .GET(
                        "/v3/api-docs",
                        request -> ServerResponse.ok()
                                .contentType(MediaType.APPLICATION_JSON)
                                .body(parsedSpec))
                .GET(
                        "/v3/api-docs.yaml",
                        request -> ServerResponse.ok()
                                .contentType(APPLICATION_YAML)
                                .body(yamlContent))
                .build();
    }
}
