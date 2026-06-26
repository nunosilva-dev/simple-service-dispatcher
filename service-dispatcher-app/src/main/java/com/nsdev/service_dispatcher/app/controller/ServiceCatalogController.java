package com.nsdev.service_dispatcher.app.controller;

import com.nsdev.service_dispatcher.api.BridgeResponse;
import com.nsdev.service_dispatcher.app.registry.DispatchableServiceRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * HTTP entry point for listing service names registered at startup.
 */
@RestController
@RequiredArgsConstructor
public class ServiceCatalogController {

    private final DispatchableServiceRegistry registry;

    /**
     * Returns the registered service names in sorted order.
     *
     * @return response envelope containing a {@code services} array
     */
    @GetMapping("/services")
    public BridgeResponse services() {
        List<String> names = new ArrayList<>(registry.registeredServiceNames());
        Collections.sort(names);

        ObjectNode data = JsonNodeFactory.instance.objectNode();
        data.putArray("services").addAll(
            names.stream()
                .map(JsonNodeFactory.instance::stringNode)
                .toList()
        );
        return BridgeResponse.ok(data);
    }
}
