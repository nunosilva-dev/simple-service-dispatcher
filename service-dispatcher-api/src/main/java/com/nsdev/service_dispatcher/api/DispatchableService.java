package com.nsdev.service_dispatcher.api;

import tools.jackson.databind.JsonNode;

/**
 * Contract implemented by startup-loaded service bundles.
 *
 * <p>Each implementation is registered as a Spring bean by the service bundle's
 * auto-configuration. The dispatcher selects the implementation by
 * {@link #serviceName()} and passes the request payload to {@link #handle(JsonNode)}.</p>
 */
public interface DispatchableService {

    /**
     * Logical service name used by external clients.
     *
     * <p>The name must be unique across loaded service bundles, should be
     * uppercase, should be stable once published, and should not contain spaces.</p>
     *
     * @return external service name
     */
    String serviceName();

    /**
     * Execute the service using the JSON payload sent by the client.
     *
     * <p>Expected business failures should be returned as
     * {@link BridgeResponse#error(String, String)}. Unexpected exceptions may be
     * caught by the registry and converted into a generic
     * {@link DispatcherErrorCodes#SERVICE_EXCEPTION} response.</p>
     *
     * @param payload request JSON payload; never null when called by the dispatcher
     * @return dispatcher response envelope
     */
    BridgeResponse handle(JsonNode payload);
}
