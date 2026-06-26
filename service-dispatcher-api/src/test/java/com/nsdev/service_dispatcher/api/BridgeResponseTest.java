package com.nsdev.service_dispatcher.api;

import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

import static org.assertj.core.api.Assertions.assertThat;

class BridgeResponseTest {

    private final ObjectMapper objectMapper = JsonMapper.shared();

    @Test
    void okResponseCanContainData() {
        ObjectNode data = JsonNodeFactory.instance.objectNode();
        data.put("value", "expected");

        BridgeResponse response = BridgeResponse.ok(data);

        assertThat(response.getStatus()).isEqualTo("OK");
        assertThat(response.getCode()).isNull();
        assertThat(response.getMessage()).isNull();
        assertThat(response.getData().at("/value").asString()).isEqualTo("expected");
    }

    @Test
    void errorResponseDefaultsBlankCodeAndNullMessage() {
        BridgeResponse response = BridgeResponse.error(StringUtils.EMPTY, null);

        assertThat(response.getStatus()).isEqualTo("ERROR");
        assertThat(response.getCode()).isEqualTo(DispatcherErrorCodes.GENERIC_ERROR);
        assertThat(response.getMessage()).isEqualTo(StringUtils.EMPTY);
        assertThat(response.getData()).isNull();
    }

    @Test
    void nullFieldsAreNotSerialized() throws Exception {
        JsonNode serialized = objectMapper.readTree(objectMapper.writeValueAsString(BridgeResponse.ok()));

        assertThat(serialized.at("/status").asString()).isEqualTo("OK");
        assertThat(serialized.has("code")).isFalse();
        assertThat(serialized.has("message")).isFalse();
        assertThat(serialized.has("data")).isFalse();
    }
}
