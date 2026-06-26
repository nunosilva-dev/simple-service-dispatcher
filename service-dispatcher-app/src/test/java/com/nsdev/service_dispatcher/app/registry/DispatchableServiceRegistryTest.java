package com.nsdev.service_dispatcher.app.registry;

import com.nsdev.service_dispatcher.api.BridgeResponse;
import com.nsdev.service_dispatcher.api.DispatchableService;
import com.nsdev.service_dispatcher.api.DispatcherErrorCodes;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DispatchableServiceRegistryTest {

    @Test
    void duplicateServiceNamesFailStartup() {
        DispatchableService first = dispatchableService("EXAMPLE_SERVICE_NAME");
        DispatchableService second = dispatchableService(" example_service_name ");

        assertThatThrownBy(() -> new DispatchableServiceRegistry(List.of(first, second)))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("Duplicate dispatchable service name 'EXAMPLE_SERVICE_NAME'");
    }

    @Test
    void blankServiceNameFailsStartup() {
        DispatchableService service = dispatchableService(" ");

        assertThatThrownBy(() -> new DispatchableServiceRegistry(List.of(service)))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("DispatchableService has blank serviceName");
    }

    @Test
    void dispatchNormalizesServiceNameAndUsesEmptyObjectWhenPayloadIsNull() {
        AtomicReference<JsonNode> capturedPayload = new AtomicReference<>();
        DispatchableService service = new DispatchableService() {
            @Override
            public String serviceName() {
                return "EXAMPLE_SERVICE_NAME";
            }

            @Override
            public BridgeResponse handle(JsonNode payload) {
                capturedPayload.set(payload);
                return BridgeResponse.ok("handled");
            }
        };

        DispatchableServiceRegistry registry = new DispatchableServiceRegistry(List.of(service));
        BridgeResponse response = registry.dispatch(" example_service_name ", null);

        assertThat(response.getStatus()).isEqualTo("OK");
        assertThat(response.getMessage()).isEqualTo("handled");
        assertThat(capturedPayload.get()).isInstanceOf(ObjectNode.class);
    }

    @Test
    void nullServiceResponseBecomesErrorResponse() {
        DispatchableService service = new DispatchableService() {
            @Override
            public String serviceName() {
                return "NULL_SERVICE";
            }

            @Override
            public BridgeResponse handle(JsonNode payload) {
                return null;
            }
        };

        DispatchableServiceRegistry registry = new DispatchableServiceRegistry(List.of(service));
        BridgeResponse response = registry.dispatch("NULL_SERVICE", null);

        assertThat(response.getStatus()).isEqualTo("ERROR");
        assertThat(response.getCode()).isEqualTo(DispatcherErrorCodes.NULL_SERVICE_RESPONSE);
        assertThat(response.getMessage()).isEqualTo("Service returned null response: NULL_SERVICE");
    }

    @Test
    void serviceExceptionBecomesErrorResponse() {
        DispatchableService service = new DispatchableService() {
            @Override
            public String serviceName() {
                return "FAILING_SERVICE";
            }

            @Override
            public BridgeResponse handle(JsonNode payload) {
                throw new IllegalStateException("failure test");
            }
        };

        DispatchableServiceRegistry registry = new DispatchableServiceRegistry(List.of(service));
        BridgeResponse response = registry.dispatch("FAILING_SERVICE", null);

        assertThat(response.getStatus()).isEqualTo("ERROR");
        assertThat(response.getCode()).isEqualTo(DispatcherErrorCodes.SERVICE_EXCEPTION);
        assertThat(response.getMessage()).isEqualTo("Unhandled exception in service FAILING_SERVICE: failure test");
    }

    private static DispatchableService dispatchableService(String serviceName) {
        return new DispatchableService() {
            @Override
            public String serviceName() {
                return serviceName;
            }

            @Override
            public BridgeResponse handle(JsonNode payload) {
                return BridgeResponse.ok();
            }
        };
    }
}
