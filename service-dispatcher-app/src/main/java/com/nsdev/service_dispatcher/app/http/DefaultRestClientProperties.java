package com.nsdev.service_dispatcher.app.http;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Deployment properties for the dispatcher-provided outbound {@code RestClient}.
 *
 * <p>All settings are optional unless OAuth2 support is explicitly enabled.
 * Service bundles are expected to call full URLs; this shared client does not
 * define a base URL.</p>
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "dispatcher.rest-client")
public class DefaultRestClientProperties {

    /**
     * Timeout used while establishing outbound HTTP connections.
     */
    private Duration connectTimeout = Duration.ofSeconds(30);

    /**
     * Timeout used while waiting for outbound HTTP responses.
     */
    private Duration readTimeout = Duration.ofSeconds(30);

    /**
     * Optional Spring resource location for a trust store used by outbound HTTPS calls.
     */
    private String trustStore;

    /**
     * Optional trust store password.
     */
    private String trustStorePassword;

    /**
     * Extra headers added to every outbound request, such as Azure APIM subscription keys.
     */
    private Map<String, String> extraHeaders = new LinkedHashMap<>();

    /**
     * OAuth2 client-credentials settings for outbound bearer-token authentication.
     */
    private OAuth2 oauth2 = new OAuth2();

    /**
     * OAuth2 client-credentials properties for the default outbound client.
     */
    @Getter
    @Setter
    public static class OAuth2 {

        /**
         * Enables OAuth2 bearer-token injection for the default outbound client.
         */
        private boolean enabled;

        /**
         * Internal client registration id used by Spring Security.
         */
        private String registrationId = "default";

        /**
         * OAuth2 token endpoint URI.
         */
        private String tokenUri;

        /**
         * OAuth2 client id.
         */
        private String clientId;

        /**
         * OAuth2 client secret.
         */
        private String clientSecret;

        /**
         * Client authentication method value, such as {@code client_secret_basic}
         * or {@code client_secret_post}.
         */
        private String clientAuthenticationMethod = "client_secret_basic";

        /**
         * Optional OAuth2 scopes requested for the client-credentials token.
         */
        private List<String> scopes = new ArrayList<>();

        /**
         * Principal name used by Spring Security to cache the authorized client.
         */
        private String principalName = "service-dispatcher";
    }
}
