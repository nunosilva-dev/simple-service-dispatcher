package com.nsdev.service_dispatcher.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Getter;
import org.apache.commons.lang3.StringUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Standard response envelope returned by the dispatcher and by
 * {@link DispatchableService} implementations.
 *
 * <p>The envelope is intentionally small so callers can handle every response
 * with the same shape: a status, an optional error code, an optional message,
 * and optional structured data.</p>
 */
@Getter
@JsonInclude(JsonInclude.Include.NON_NULL)
public class BridgeResponse {

    private String status;
    private String code;
    private String message;
    private JsonNode data;

    private BridgeResponse() {
    }

    /**
     * Creates a successful response without message or data.
     *
     * @return response with status {@code OK}
     */
    public static BridgeResponse ok() {
        BridgeResponse response = new BridgeResponse();
        response.status = "OK";
        return response;
    }

    /**
     * Creates a successful response with a human-readable message.
     *
     * @param message response message
     * @return response with status {@code OK}
     */
    public static BridgeResponse ok(String message) {
        BridgeResponse response = ok();
        response.message = message;
        return response;
    }

    /**
     * Creates a successful response with structured JSON data.
     *
     * @param data structured response data
     * @return response with status {@code OK}
     */
    public static BridgeResponse ok(JsonNode data) {
        BridgeResponse response = ok();
        response.data = data;
        return response;
    }

    /**
     * Creates a successful response with a message and structured JSON data.
     *
     * @param message response message
     * @param data structured response data
     * @return response with status {@code OK}
     */
    public static BridgeResponse ok(String message, JsonNode data) {
        BridgeResponse response = ok(message);
        response.data = data;
        return response;
    }

    /**
     * Creates a successful response with structured object data.
     *
     * @param data structured object data
     * @return response with status {@code OK}
     */
    public static BridgeResponse ok(ObjectNode data) {
        return ok((JsonNode) data);
    }

    /**
     * Creates an error response.
     *
     * <p>Blank or null codes are normalized to
     * {@link DispatcherErrorCodes#GENERIC_ERROR}; null messages are normalized
     * to {@link StringUtils#EMPTY}.</p>
     *
     * @param code stable machine-readable error code
     * @param message human-readable error message
     * @return response with status {@code ERROR}
     */
    public static BridgeResponse error(String code, String message) {
        BridgeResponse response = new BridgeResponse();
        response.status = "ERROR";
        response.code = code == null || code.isBlank() ? DispatcherErrorCodes.GENERIC_ERROR : code;
        response.message = message == null ? StringUtils.EMPTY : message;
        return response;
    }
}
