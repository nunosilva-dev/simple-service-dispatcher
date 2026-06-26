package com.nsdev.service_dispatcher.api;

import lombok.experimental.UtilityClass;

/**
 * Stable error codes returned in {@link BridgeResponse#error(String, String)}
 * responses.
 *
 * <p>These constants are part of the public API so service bundles and clients
 * can assert against known dispatcher failures without duplicating string
 * literals.</p>
 */
@UtilityClass
public class DispatcherErrorCodes {

    /**
     * Fallback error code used when an error response is created with a blank code.
     */
    public static final String GENERIC_ERROR = "ERROR";

    /**
     * The dispatch request body was missing.
     */
    public static final String MISSING_REQUEST = "MISSING_REQUEST";

    /**
     * The request body could not be parsed as JSON.
     */
    public static final String INVALID_JSON = "INVALID_JSON";

    /**
     * An unexpected controller-level dispatcher failure occurred.
     */
    public static final String CONTROLLER_ERROR = "CONTROLLER_ERROR";

    /**
     * The dispatch request did not include a service name.
     */
    public static final String MISSING_SERVICE = "MISSING_SERVICE";

    /**
     * No loaded service bundle registered the requested service name.
     */
    public static final String UNKNOWN_SERVICE = "UNKNOWN_SERVICE";

    /**
     * A service implementation returned null instead of a response envelope.
     */
    public static final String NULL_SERVICE_RESPONSE = "NULL_SERVICE_RESPONSE";

    /**
     * A service implementation threw an unexpected exception.
     */
    public static final String SERVICE_EXCEPTION = "SERVICE_EXCEPTION";
}
