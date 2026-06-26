package com.nsdev.service_dispatcher.app.http;

import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.client.*;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.client.OAuth2ClientHttpRequestInterceptor;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.web.client.RestClient;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import java.io.InputStream;
import java.net.http.HttpClient;
import java.security.KeyStore;
import java.util.Map;

/**
 * Creates the dispatcher-wide default outbound {@link RestClient}.
 *
 * <p>Service bundles can inject {@link RestClient} directly. This bean is
 * marked {@link Primary}, so it remains the default candidate even when other
 * RestClient beans exist. The client is deliberately shared and
 * deployment-configurable so the same plugin artifact can run with no auth,
 * static headers, custom TLS trust, or OAuth2 client credentials depending on
 * the target customer environment.</p>
 */
@Configuration
@RequiredArgsConstructor
@EnableConfigurationProperties(DefaultRestClientProperties.class)
public class DefaultRestClientConfiguration {

    /**
     * Bean name for the primary outbound {@link RestClient}.
     *
     * <p>Most service code should inject {@link RestClient} by type instead of
     * using this name.</p>
     */
    public static final String DEFAULT_REST_CLIENT = "defaultRestClient";

    /**
     * Bean name for the optional OAuth2 manager used by the default outbound client.
     */
    public static final String DEFAULT_OAUTH2_AUTHORIZED_CLIENT_MANAGER =
            "defaultRestClientOAuth2AuthorizedClientManager";

    private final ResourceLoader resourceLoader;

    /**
     * Provides a {@link RestClient.Builder} when the runtime has not already
     * configured one.
     *
     * @return default RestClient builder
     */
    @Bean
    @ConditionalOnMissingBean(RestClient.Builder.class)
    public RestClient.Builder defaultRestClientBuilder() {
        return RestClient.builder();
    }

    /**
     * Creates the primary outbound {@link RestClient}.
     *
     * <p>The resulting client has no base URL. Callers should provide full URLs
     * so the same configured client can reach different remote systems.</p>
     *
     * @param builder RestClient builder
     * @param properties deployment properties
     * @param authorizedClientManager optional OAuth2 authorized client manager
     * @return configured default outbound client
     * @throws Exception if trust store configuration cannot be loaded
     */
    @Bean(DEFAULT_REST_CLIENT)
    @Primary
    @ConditionalOnMissingBean(name = DEFAULT_REST_CLIENT)
    public RestClient defaultRestClient(
            RestClient.Builder builder,
            DefaultRestClientProperties properties,
            @Qualifier(DEFAULT_OAUTH2_AUTHORIZED_CLIENT_MANAGER)
            ObjectProvider<OAuth2AuthorizedClientManager> authorizedClientManager
    ) throws Exception {
        applyExtraHeaders(builder, properties.getExtraHeaders());
        builder.requestFactory(requestFactory(properties));

        if (properties.getOauth2().isEnabled()) {
            builder.requestInterceptor(oauth2Interceptor(properties, authorizedClientManager.getObject()));
        }

        return builder.build();
    }

    /**
     * Creates the OAuth2 manager used to obtain client-credentials bearer tokens.
     *
     * @param properties deployment properties
     * @return authorized client manager for the default outbound client
     */
    @Bean(DEFAULT_OAUTH2_AUTHORIZED_CLIENT_MANAGER)
    @ConditionalOnMissingBean(name = DEFAULT_OAUTH2_AUTHORIZED_CLIENT_MANAGER)
    @ConditionalOnProperty(
            prefix = "dispatcher.rest-client.oauth2",
            name = "enabled",
            havingValue = "true"
    )
    public OAuth2AuthorizedClientManager defaultRestClientOAuth2AuthorizedClientManager(
            DefaultRestClientProperties properties
    ) {
        DefaultRestClientProperties.OAuth2 oauth2 = properties.getOauth2();
        validateOAuth2Properties(oauth2);

        ClientRegistration clientRegistration = ClientRegistration
                .withRegistrationId(oauth2.getRegistrationId())
                .clientId(oauth2.getClientId())
                .clientSecret(oauth2.getClientSecret())
                .clientAuthenticationMethod(clientAuthenticationMethod(oauth2.getClientAuthenticationMethod()))
                .authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
                .tokenUri(oauth2.getTokenUri())
                .scope(oauth2.getScopes())
                .clientName(oauth2.getRegistrationId())
                .build();

        AuthorizedClientServiceOAuth2AuthorizedClientManager manager = getAuthorizedClientServiceOAuth2AuthorizedClientManager(clientRegistration);
        OAuth2AuthorizedClientProvider authorizedClientProvider =
                OAuth2AuthorizedClientProviderBuilder.builder()
                        .clientCredentials()
                        .build();
        manager.setAuthorizedClientProvider(authorizedClientProvider);
        return manager;
    }

    private static @NonNull AuthorizedClientServiceOAuth2AuthorizedClientManager getAuthorizedClientServiceOAuth2AuthorizedClientManager(ClientRegistration clientRegistration) {
        InMemoryClientRegistrationRepository registrationRepository =
                new InMemoryClientRegistrationRepository(clientRegistration);
        InMemoryOAuth2AuthorizedClientService authorizedClientService =
                new InMemoryOAuth2AuthorizedClientService(registrationRepository);
        return new AuthorizedClientServiceOAuth2AuthorizedClientManager(
                        registrationRepository,
                        authorizedClientService
                );
    }

    private JdkClientHttpRequestFactory requestFactory(DefaultRestClientProperties properties)
            throws Exception {
        HttpClient.Builder httpClientBuilder = HttpClient.newBuilder();

        if (properties.getConnectTimeout() != null) {
            httpClientBuilder.connectTimeout(properties.getConnectTimeout());
        }

        if (StringUtils.isNotBlank(properties.getTrustStore())) {
            httpClientBuilder.sslContext(sslContext(properties));
        }

        JdkClientHttpRequestFactory requestFactory =
                new JdkClientHttpRequestFactory(httpClientBuilder.build());

        if (properties.getReadTimeout() != null) {
            requestFactory.setReadTimeout(properties.getReadTimeout());
        }

        return requestFactory;
    }

    private SSLContext sslContext(DefaultRestClientProperties properties) throws Exception {
        Resource trustStore = resourceLoader.getResource(properties.getTrustStore());

        if (!trustStore.exists()) {
            throw new IllegalStateException(String.format(
                    "Configured REST client trust store does not exist: %s",
                    properties.getTrustStore()
            ));
        }

        KeyStore keyStore = KeyStore.getInstance(KeyStore.getDefaultType());
        try (InputStream inputStream = trustStore.getInputStream()) {
            keyStore.load(inputStream, password(properties.getTrustStorePassword()));
        }

        TrustManagerFactory trustManagerFactory =
                TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        trustManagerFactory.init(keyStore);

        SSLContext sslContext = SSLContext.getInstance("TLS");
        sslContext.init(null, trustManagerFactory.getTrustManagers(), null);
        return sslContext;
    }

    private static void applyExtraHeaders(
            RestClient.Builder builder,
            Map<String, String> extraHeaders
    ) {
        if (extraHeaders == null) {
            return;
        }

        extraHeaders.forEach((name, value) -> {
            if (StringUtils.isNotBlank(name) && value != null) {
                builder.defaultHeader(name, value);
            }
        });
    }

    private static OAuth2ClientHttpRequestInterceptor oauth2Interceptor(
            DefaultRestClientProperties properties,
            OAuth2AuthorizedClientManager authorizedClientManager
    ) {
        DefaultRestClientProperties.OAuth2 oauth2 = properties.getOauth2();
        OAuth2ClientHttpRequestInterceptor interceptor =
                new OAuth2ClientHttpRequestInterceptor(authorizedClientManager);

        interceptor.setClientRegistrationIdResolver(request -> oauth2.getRegistrationId());
        interceptor.setPrincipalResolver(request ->
                UsernamePasswordAuthenticationToken.authenticated(
                        oauth2.getPrincipalName(),
                        StringUtils.EMPTY,
                        AuthorityUtils.NO_AUTHORITIES
                )
        );
        return interceptor;
    }

    private static void validateOAuth2Properties(DefaultRestClientProperties.OAuth2 oauth2) {
        requireProperty(oauth2.getRegistrationId(), "dispatcher.rest-client.oauth2.registration-id");
        requireProperty(oauth2.getTokenUri(), "dispatcher.rest-client.oauth2.token-uri");
        requireProperty(oauth2.getClientId(), "dispatcher.rest-client.oauth2.client-id");
        requireProperty(oauth2.getClientSecret(), "dispatcher.rest-client.oauth2.client-secret");
        requireProperty(
                oauth2.getClientAuthenticationMethod(),
                "dispatcher.rest-client.oauth2.client-authentication-method"
        );
        requireProperty(oauth2.getPrincipalName(), "dispatcher.rest-client.oauth2.principal-name");
    }

    private static void requireProperty(String value, String propertyName) {
        if (StringUtils.isBlank(value)) {
            throw new IllegalStateException(String.format(
                    "Property '%s' is required when default REST client OAuth2 is enabled",
                    propertyName
            ));
        }
    }

    private static char[] password(String value) {
        return value == null ? null : value.toCharArray();
    }

    private static ClientAuthenticationMethod clientAuthenticationMethod(String value) {
        return StringUtils.isBlank(value)
                ? ClientAuthenticationMethod.CLIENT_SECRET_BASIC
                : new ClientAuthenticationMethod(value);
    }
}
