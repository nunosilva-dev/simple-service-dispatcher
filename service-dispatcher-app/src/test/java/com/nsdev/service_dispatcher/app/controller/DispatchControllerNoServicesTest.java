package com.nsdev.service_dispatcher.app.controller;

import com.nsdev.service_dispatcher.api.DispatcherErrorCodes;
import com.nsdev.service_dispatcher.app.ServiceDispatcherApplication;
import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
    classes = ServiceDispatcherApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
class DispatchControllerNoServicesTest {

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = JsonMapper.shared();

    @LocalServerPort
    private int port;

    @Value("${server.servlet.context-path:}")
    private String contextPath;

    @Test
    void unknownServiceReturnsError() throws Exception {
        HttpResponse<String> response = postJson("/dispatch", """
            {
              "service": "EXAMPLE_SERVICE_NAME",
              "payload": {}
            }
            """);
        JsonNode body = body(response);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(body.at("/status").asString()).isEqualTo("ERROR");
        assertThat(body.at("/code").asString()).isEqualTo(DispatcherErrorCodes.UNKNOWN_SERVICE);
        assertThat(body.at("/message").asString()).isEqualTo("No service registered for: EXAMPLE_SERVICE_NAME");
    }

    @Test
    void missingServiceReturnsError() throws Exception {
        HttpResponse<String> response = postJson("/dispatch", """
            {
              "payload": {}
            }
            """);
        JsonNode body = body(response);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(body.at("/status").asString()).isEqualTo("ERROR");
        assertThat(body.at("/code").asString()).isEqualTo(DispatcherErrorCodes.MISSING_SERVICE);
        assertThat(body.at("/message").asString()).isEqualTo("Request field 'service' is required");
    }

    @Test
    void missingRequestBodyReturnsError() throws Exception {
        HttpResponse<String> response = postJson("/dispatch", StringUtils.EMPTY);
        JsonNode body = body(response);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(body.at("/status").asString()).isEqualTo("ERROR");
        assertThat(body.at("/code").asString()).isEqualTo(DispatcherErrorCodes.MISSING_REQUEST);
        assertThat(body.at("/message").asString()).isEqualTo("Request body is required");
    }

    @Test
    void actuatorHealthReturnsUp() throws Exception {
        HttpResponse<String> response = get("/actuator/health");
        JsonNode body = body(response);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(body.at("/status").asString()).isEqualTo("UP");
    }

    @Test
    void malformedJsonReturnsError() throws Exception {
        HttpResponse<String> response = postJson("/dispatch", "{");
        JsonNode body = body(response);

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(body.at("/status").asString()).isEqualTo("ERROR");
        assertThat(body.at("/code").asString()).isEqualTo(DispatcherErrorCodes.INVALID_JSON);
        assertThat(body.at("/message").asString()).isEqualTo("Request body is not valid JSON");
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
}
