package com.nsdev.service_dispatcher.app.registry;

import com.nsdev.service_dispatcher.api.BridgeResponse;
import com.nsdev.service_dispatcher.api.DispatchableService;
import com.nsdev.service_dispatcher.api.DispatcherErrorCodes;
import lombok.extern.java.Log;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.JsonNodeFactory;

import java.util.*;
import java.util.logging.Level;

/**
 * Registry of startup-loaded {@link DispatchableService} beans.
 *
 * <p>The registry normalizes service names, rejects blank or duplicate names at
 * startup, and dispatches requests to the matching service implementation.</p>
 */
@Log
@Service
public class DispatchableServiceRegistry {

    private final Map<String, DispatchableService> servicesByName;

    /**
     * Creates the registry from all available service beans.
     *
     * @param services service beans discovered by Spring
     */
    public DispatchableServiceRegistry(List<DispatchableService> services) {
        Map<String, DispatchableService> map = new LinkedHashMap<>();

        for (DispatchableService service : services) {
            String name = normalize(service.serviceName());

            if (name.isBlank()) {
                throw new IllegalStateException(
                        String.format(
                                "DispatchableService has blank serviceName: %s",
                                service.getClass().getName()
                        )
                );
            }

            DispatchableService existing = map.putIfAbsent(name, service);

            if (existing != null) {
                throw new IllegalStateException(
                        String.format(
                                "Duplicate dispatchable service name '%s' found in %s and %s",
                                name,
                                existing.getClass().getName(),
                                service.getClass().getName()
                        )
                );
            }
        }

        this.servicesByName = Collections.unmodifiableMap(map);

        log.log(
                Level.INFO,
                () -> String.format(
                        "Registered %d dispatchable service(s)",
                        this.servicesByName.size()
                )
        );

        this.servicesByName.forEach((name, service) ->
                log.log(
                        Level.INFO,
                        () -> String.format(
                                "Registered dispatchable service [%s] -> %s",
                                name,
                                service.getClass().getName()
                        )
                )
        );
    }

    /**
     * Dispatches a request to a registered service.
     *
     * @param serviceName requested service name
     * @param payload request payload; null is treated as an empty JSON object
     * @return service response or dispatcher error envelope
     */
    public BridgeResponse dispatch(String serviceName, JsonNode payload) {
        String normalizedName = normalize(serviceName);

        if (normalizedName.isBlank()) {
            return BridgeResponse.error(
                    DispatcherErrorCodes.MISSING_SERVICE,
                    "Request field 'service' is required"
            );
        }

        DispatchableService service = servicesByName.get(normalizedName);

        if (service == null) {
            return BridgeResponse.error(
                    DispatcherErrorCodes.UNKNOWN_SERVICE,
                    String.format("No service registered for: %s", normalizedName)
            );
        }

        try {
            JsonNode safePayload = payload == null
                    ? JsonNodeFactory.instance.objectNode()
                    : payload;

            BridgeResponse response = service.handle(safePayload);

            if (response == null) {
                return BridgeResponse.error(
                        DispatcherErrorCodes.NULL_SERVICE_RESPONSE,
                        String.format("Service returned null response: %s", normalizedName)
                );
            }

            return response;
        } catch (Exception e) {
            log.log(
                    Level.SEVERE,
                    e,
                    () -> String.format("Unhandled exception in dispatchable service [%s]", normalizedName)
            );

            return BridgeResponse.error(
                    DispatcherErrorCodes.SERVICE_EXCEPTION,
                    String.format("Unhandled exception in service %s: %s", normalizedName, e.getMessage())
            );
        }
    }

    /**
     * Returns the normalized names of services registered at startup.
     *
     * @return immutable set of registered service names
     */
    public Set<String> registeredServiceNames() {
        return servicesByName.keySet();
    }

    private static String normalize(String serviceName) {
        return serviceName == null
                ? StringUtils.EMPTY
                : serviceName.trim().toUpperCase(Locale.ROOT);
    }
}