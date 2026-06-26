package com.nsdev.service_dispatcher.app.controller;

import com.nsdev.service_dispatcher.api.BridgeResponse;
import com.nsdev.service_dispatcher.api.DispatcherErrorCodes;
import com.nsdev.service_dispatcher.app.dto.DispatchRequest;
import com.nsdev.service_dispatcher.app.registry.DispatchableServiceRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP entry point for dispatching requests to registered service bundles.
 */
@RestController
@RequiredArgsConstructor
public class DispatchController {

    private final DispatchableServiceRegistry registry;

    /**
     * Dispatches a request to the service named in the request body.
     *
     * @param request dispatch request body
     * @return service response or dispatcher error envelope
     */
    @PostMapping(
            value = "/dispatch",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public BridgeResponse dispatch(@RequestBody(required = false) DispatchRequest request) {
        if (request == null) {
            return BridgeResponse.error(
                    DispatcherErrorCodes.MISSING_REQUEST,
                    "Request body is required"
            );
        }

        return registry.dispatch(request.getService(), request.getPayload());
    }
}
