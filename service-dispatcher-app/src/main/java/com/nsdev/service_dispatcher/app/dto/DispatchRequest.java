package com.nsdev.service_dispatcher.app.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import tools.jackson.databind.JsonNode;

/**
 * Request body accepted by the dispatcher endpoint.
 */
@Getter
@Setter
@NoArgsConstructor
public class DispatchRequest {

    /**
     * Logical service name requested by the client.
     */
    private String service;

    /**
     * Arbitrary JSON payload passed to the selected service.
     */
    private JsonNode payload;
}