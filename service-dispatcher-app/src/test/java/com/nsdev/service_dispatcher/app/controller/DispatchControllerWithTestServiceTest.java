package com.nsdev.service_dispatcher.app.controller;

import com.nsdev.service_dispatcher.api.BridgeResponse;
import com.nsdev.service_dispatcher.api.DispatchableService;
import com.nsdev.service_dispatcher.app.ServiceDispatcherApplication;
import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
    classes = {
        ServiceDispatcherApplication.class,
        DispatchControllerWithTestServiceTest.TestServiceConfiguration.class
    },
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
class DispatchControllerWithTestServiceTest {

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = JsonMapper.shared();

    @LocalServerPort
    private int port;

    @Value("${server.servlet.context-path:}")
    private String contextPath;

    @Test
    void dispatchCallsRegisteredService() throws Exception {
        HttpResponse<String> response = postJson("/dispatch", """
            {
              "service": "EXAMPLE_SERVICE_NAME",
              "payload": {}
            }
            """);
        JsonNode body = body(response);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(body.at("/status").asString()).isEqualTo("OK");
        assertThat(body.at("/data/handledBy").asString()).isEqualTo("EXAMPLE_SERVICE_NAME");
    }

    @Test
    void servicesReturnsRegisteredServiceNames() throws Exception {
        HttpResponse<String> response = get("/services");
        JsonNode body = body(response);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(body.at("/status").asString()).isEqualTo("OK");
        assertThat(body.at("/data/services/0").asString()).isEqualTo("EXAMPLE_SERVICE_NAME");
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri(path))
            .GET()
            .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> postJson(String path, String json) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri(path))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json))
            .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode body(HttpResponse<String> response) throws Exception {
        return objectMapper.readTree(response.body());
    }

    private URI uri(String path) {
        return URI.create(String.format(
            "http://localhost:%d%s%s",
            port,
            normalizedContextPath(),
            path
        ));
    }

    private String normalizedContextPath() {
        String value = Objects.toString(contextPath, StringUtils.EMPTY);

        if (value.endsWith("/")) {
            return value.substring(0, value.length() - 1);
        }

        return value;
    }

    @TestConfiguration
    static class TestServiceConfiguration {

        @Bean
        DispatchableService exampleDispatchableService() {
            return new DispatchableService() {
                @Override
                public String serviceName() {
                    return "EXAMPLE_SERVICE_NAME";
                }

                @Override
                public BridgeResponse handle(JsonNode payload) {
                    ObjectNode data = JsonNodeFactory.instance.objectNode();
                    data.put("handledBy", "EXAMPLE_SERVICE_NAME");
                    return BridgeResponse.ok(data);
                }
            };
        }
    }
}
