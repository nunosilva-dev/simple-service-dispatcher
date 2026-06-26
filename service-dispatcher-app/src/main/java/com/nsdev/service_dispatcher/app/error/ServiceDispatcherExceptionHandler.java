package com.nsdev.service_dispatcher.app.error;

import com.nsdev.service_dispatcher.api.BridgeResponse;
import com.nsdev.service_dispatcher.api.DispatcherErrorCodes;
import lombok.extern.java.Log;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.logging.Level;

/**
 * Converts controller-level exceptions into the standard response envelope.
 */
@RestControllerAdvice
@Log
public class ServiceDispatcherExceptionHandler {

    /**
     * Handles malformed JSON request bodies.
     *
     * @param exception JSON parsing exception
     * @return bad-request error response
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<BridgeResponse> handleInvalidJson(
            HttpMessageNotReadableException exception
    ) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(BridgeResponse.error(
                        DispatcherErrorCodes.INVALID_JSON,
                        "Request body is not valid JSON"
                ));
    }

    /**
     * Handles unexpected dispatcher exceptions that escape controller code.
     *
     * @param exception unexpected exception
     * @return internal-server-error response
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<BridgeResponse> handleUnexpectedException(Exception exception) {
        log.log(Level.SEVERE, "Unexpected dispatcher error", exception);

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(BridgeResponse.error(
                        DispatcherErrorCodes.CONTROLLER_ERROR,
                        "Unexpected dispatcher error"
                ));
    }
}