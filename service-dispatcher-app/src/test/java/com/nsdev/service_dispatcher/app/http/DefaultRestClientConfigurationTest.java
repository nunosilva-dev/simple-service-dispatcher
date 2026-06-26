package com.nsdev.service_dispatcher.app.http;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.web.client.RestClient;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class DefaultRestClientConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(DefaultRestClientConfiguration.class)
            .withBean(RestClient.Builder.class, RestClient::builder);

    @Test
    void createsDefaultRestClientWithoutOptionalConfiguration() {
        contextRunner.run(context -> {
            RestClient restClient = context.getBean(RestClient.class);
            RestClient defaultRestClient = context.getBean(
                    DefaultRestClientConfiguration.DEFAULT_REST_CLIENT,
                    RestClient.class
            );

            assertThat(context)
                    .hasBean(DefaultRestClientConfiguration.DEFAULT_REST_CLIENT)
                    .doesNotHaveBean(DefaultRestClientConfiguration.DEFAULT_OAUTH2_AUTHORIZED_CLIENT_MANAGER);
            assertThat(restClient).isSameAs(defaultRestClient);
        });
    }

    @Test
    void defaultRestClientIsPrimaryWhenAnotherRestClientBeanExists() {
        contextRunner
                .withBean("customRestClient", RestClient.class, RestClient::create)
                .run(context -> {
                    RestClient autowiredRestClient = context.getBean(RestClient.class);
                    RestClient defaultRestClient = context.getBean(
                            DefaultRestClientConfiguration.DEFAULT_REST_CLIENT,
                            RestClient.class
                    );
                    RestClient customRestClient = context.getBean("customRestClient", RestClient.class);

                    assertThat(autowiredRestClient).isSameAs(defaultRestClient);
                    assertThat(autowiredRestClient).isNotSameAs(customRestClient);
                });
    }

    @Test
    void appliesConfiguredExtraHeaders() throws Exception {
        AtomicReference<String> subscriptionKey = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/ping", exchange -> {
            subscriptionKey.set(exchange.getRequestHeaders().getFirst("Ocp-Apim-Subscription-Key"));
            byte[] body = "pong".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();

        try {
            contextRunner
                    .withPropertyValues(
                            "dispatcher.rest-client.extra-headers.Ocp-Apim-Subscription-Key=test-key"
                    )
                    .run(context -> {
                        RestClient restClient = context.getBean(
                                DefaultRestClientConfiguration.DEFAULT_REST_CLIENT,
                                RestClient.class
                        );

                        String body = restClient.get()
                                .uri(String.format(
                                        "http://localhost:%d/ping",
                                        server.getAddress().getPort()
                                ))
                                .retrieve()
                                .body(String.class);

                        assertThat(body).isEqualTo("pong");
                        assertThat(subscriptionKey).hasValue("test-key");
                    });
        } finally {
            server.stop(0);
        }
    }

    @Test
    void createsOAuth2ManagerWhenOAuth2IsConfigured() {
        contextRunner
                .withPropertyValues(
                        "dispatcher.rest-client.oauth2.enabled=true",
                        "dispatcher.rest-client.oauth2.token-uri=https://login.example.test/oauth2/token",
                        "dispatcher.rest-client.oauth2.client-id=test-client",
                        "dispatcher.rest-client.oauth2.client-secret=test-secret",
                        "dispatcher.rest-client.oauth2.scopes[0]=scope-a"
                )
                .run(context -> assertThat(context)
                        .hasSingleBean(OAuth2AuthorizedClientManager.class)
                        .hasBean(DefaultRestClientConfiguration.DEFAULT_REST_CLIENT));
    }

    @Test
    void failsFastWhenOAuth2IsEnabledWithoutRequiredProperties() {
        contextRunner
                .withPropertyValues(
                        "dispatcher.rest-client.oauth2.enabled=true",
                        "dispatcher.rest-client.oauth2.client-id=test-client",
                        "dispatcher.rest-client.oauth2.client-secret=test-secret"
                )
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasMessageContaining("dispatcher.rest-client.oauth2.token-uri");
                });
    }
}
