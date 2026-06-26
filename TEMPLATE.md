# Dispatcher Plugin Template

Use this template when creating a simple service plugin for `service-dispatcher-app`.

This plugin model is startup-time classpath extension. A plugin is a normal JAR placed on the dispatcher runtime classpath, usually in the deployment directory's `plugins/` folder. It is not a Spring Boot application and it is not hot-loaded.

## Project Shape

Recommended layout:

```text
example-plugin/
  pom.xml
  README.md
  src/main/java/com/example/service_dispatcher/plugins/example/
    autoconfig/
      ExamplePluginAutoConfiguration.java
    service/
      ExampleService.java
      AnotherExampleService.java
    support/
      ExamplePayload.java
      ExamplePluginProperties.java
  src/main/resources/META-INF/spring/
    org.springframework.boot.autoconfigure.AutoConfiguration.imports
  src/test/java/...
```

The intended first usage is a multi-module repository where each business-area module builds one deployable plugin JAR. For example:

```text
example-plugin-project/
  pom.xml
  example-plugin/
    pom.xml
  another-example-plugin/
    pom.xml
  third-example-plugin/
    pom.xml
```

Each plugin JAR can contain one or many `DispatchableService` beans for that business area.

## Maven Rules

The plugin should produce a normal JAR:

```xml
<packaging>jar</packaging>
```

Do not configure `spring-boot-maven-plugin` to repackage the plugin. The dispatcher app is executable; the plugin is just a library.

Minimum dependencies:

```xml
<dependency>
    <groupId>com.nsdev</groupId>
    <artifactId>service-dispatcher-api</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</dependency>
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-autoconfigure</artifactId>
</dependency>
<dependency>
    <groupId>tools.jackson.core</groupId>
    <artifactId>jackson-databind</artifactId>
</dependency>
```

For Java:

```xml
<maven.compiler.release>17</maven.compiler.release>
```

Lombok is fine for DTOs/properties, but keep it `provided` and annotation-processor only. Do not package Lombok as a runtime dependency.

## Service Contract

Each service implements:

```java
import com.nsdev.service_dispatcher.api.BridgeResponse;
import com.nsdev.service_dispatcher.api.DispatchableService;
import tools.jackson.databind.JsonNode;

public class ExampleService implements DispatchableService {

    public static final String SERVICE_NAME = "EXAMPLE_SERVICE";

    @Override
    public String serviceName() {
        return SERVICE_NAME;
    }

    @Override
    public BridgeResponse handle(JsonNode payload) {
        // Convert JsonNode to a DTO, validate, execute, return BridgeResponse.
    }
}
```

Service name rules:

- Uppercase.
- Stable after publication.
- Unique across all loaded plugins.
- No spaces.
- Treat it as an external API contract.

Do not annotate service classes with `@Component`. Register them through plugin auto-configuration instead.

## Payload DTO Pattern

The dispatcher calls services with `JsonNode`, but service logic should process a typed DTO.

Recommended flow:

```text
JsonNode payload
  -> validate JSON shape and field formats
  -> convert to typed DTO
  -> normalize DTO values
  -> execute service logic
  -> return BridgeResponse.ok(message)
```

Example:

```java
public BridgeResponse handle(JsonNode payload) {
    List<String> errors = validate(payload);
    if (!errors.isEmpty()) {
        return BridgeResponse.error("INVALID_PAYLOAD", String.join("; ", errors));
    }

    ExamplePayload dto;
    try {
        dto = objectMapper.treeToValue(payload, ExamplePayload.class);
    } catch (JacksonException e) {
        return BridgeResponse.error("INVALID_PAYLOAD", "Payload could not be converted to ExamplePayload");
    }

    normalize(dto);

    return BridgeResponse.ok("Request " + dto.getRequestId() + " accepted for action " + dto.getAction());
}
```

Validation quirks:

- Check that payload is a JSON object before mapping.
- Reject missing required fields.
- Reject wrong JSON types before DTO conversion.
- Validate enum-like strings manually or with a dedicated enum strategy.
- Validate date/time strings before using them.
- Return `BridgeResponse.error(...)` for expected payload problems.
- Prefer `BridgeResponse.ok(message)` for successful business operations.
- Add `data` only when the caller or use case needs structured response details.
- Let truly unexpected failures bubble if the dispatcher registry is responsible for generic service exception handling.

Use Jackson 3 package names in this project:

```java
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
```

The core API uses `tools.jackson.databind.JsonNode`, not `com.fasterxml.jackson.databind.JsonNode`.

Minimal conversion example:

```java
@Getter
@Setter
@NoArgsConstructor
public class ExamplePayload {
    private String requestId;
    private String action;
    private String occurredAt;
    private Boolean includeDetails;
}
```

```java
private final ObjectMapper objectMapper = JsonMapper.shared();

public BridgeResponse handle(JsonNode payload) {
    ExamplePayload dto;
    try {
        dto = objectMapper.treeToValue(payload, ExamplePayload.class);
    } catch (JacksonException e) {
        return BridgeResponse.error("INVALID_PAYLOAD", "Payload must match ExamplePayload");
    }

    return BridgeResponse.ok("Request " + dto.getRequestId() + " accepted for action " + dto.getAction());
}
```

In production service code, validate the JSON shape before conversion so bad field types and missing required values produce useful errors.

Optional `data` example:

```java
public BridgeResponse handle(JsonNode payload) {
    ExamplePayload dto;
    try {
        dto = objectMapper.treeToValue(payload, ExamplePayload.class);
    } catch (JacksonException e) {
        return BridgeResponse.error("INVALID_PAYLOAD", "Payload must match ExamplePayload");
    }

    String message = "Request " + dto.getRequestId() + " accepted for action " + dto.getAction();
    if (!Boolean.TRUE.equals(dto.getIncludeDetails())) {
        return BridgeResponse.ok(message);
    }

    ObjectNode data = JsonNodeFactory.instance.objectNode();
    data.put("requestId", dto.getRequestId());
    data.put("action", dto.getAction());
    data.put("occurredAt", dto.getOccurredAt());
    data.put("detailsIncluded", true);
    return BridgeResponse.ok(message, data);
}
```

Treat `data` as an edge case for useful structured output. It is not necessary for most successful dispatch calls.

## Auto-Configuration

Create one auto-configuration class per plugin:

```java
package com.nsdev.service_dispatcher.plugins.example.autoconfig;

import com.nsdev.service_dispatcher.plugins.example.service.AnotherExampleService;
import com.nsdev.service_dispatcher.plugins.example.service.ExampleService;
import com.nsdev.service_dispatcher.api.DispatchableService;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
public class ExamplePluginAutoConfiguration {

    @Bean
    public DispatchableService exampleService() {
        return new ExampleService();
    }

    @Bean
    public DispatchableService anotherExampleService() {
        return new AnotherExampleService();
    }
}
```

This is the plugin registration point. The dispatcher should not need to component-scan plugin packages.

## Required META-INF File

This file is mandatory:

```text
src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
```

Content:

```text
com.nsdev.service_dispatcher.plugins.example.autoconfig.ExamplePluginAutoConfiguration
```

Rules:

- One fully qualified auto-configuration class name per line.
- No YAML.
- No JSON.
- Do not use the old `spring.factories` pattern.
- If this file is missing or the class name is wrong, the plugin JAR can be present but no service beans will appear.

## Configuration Properties

The plugin shares the dispatcher Spring `Environment`. It can read properties from the dispatcher deployment:

- `application.yml`
- `application.properties`
- profile-specific config
- environment variables
- system properties
- command-line args

Prefer namespaced keys:

```yaml
dispatcher:
  plugins:
      example:
        enabled: true
```

Plugin properties class:

```java
@Getter
@Setter
@ConfigurationProperties(prefix = "dispatcher.plugins.example")
public class ExamplePluginProperties {
    private boolean enabled = true;
}
```

Auto-config:

```java
@AutoConfiguration
@EnableConfigurationProperties(ExamplePluginProperties.class)
public class ExamplePluginAutoConfiguration {

    @Bean
    @ConditionalOnProperty(
        prefix = "dispatcher.plugins.example",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = true
    )
    public DispatchableService exampleService(ExamplePluginProperties properties) {
        return new ExampleService(properties);
    }
}
```

Do not rely on config files inside the plugin JAR for client-specific runtime values. Put runtime config next to the dispatcher deployment.

## Dispatcher Beans

Plugin auto-configuration can inject beans defined by the dispatcher because both run in the same Spring application context.

The dispatcher app provides a primary `RestClient` bean. Plugin service code can inject `RestClient` directly without a qualifier; the dispatcher-provided client is the default autowire candidate. It is plain by default, expects service code to call full URLs, and can be configured per deployment with:

```yaml
dispatcher:
  rest-client:
      connect-timeout: 30s
      read-timeout: 30s
      extra-headers:
        Ocp-Apim-Subscription-Key: ${APIM_SUBSCRIPTION_KEY}
      trust-store: file:/opt/certs/client-truststore.p12
      trust-store-password: ${REST_CLIENT_TRUST_STORE_PASSWORD}
      oauth2:
        enabled: true
        token-uri: https://login.example.com/oauth2/token
        client-id: ${REST_CLIENT_CLIENT_ID}
        client-secret: ${REST_CLIENT_CLIENT_SECRET}
        client-authentication-method: client_secret_basic
        scopes:
          - api.read
```

Only configure the keys a deployment needs. Leave `oauth2.enabled` unset or `false` for clients that do not need bearer-token authentication.

Example:

```java
@Bean
public DispatchableService exampleService(RestClient restClient) {
    return new ExampleService(restClient);
}
```

If the bean might not exist, use optional injection:

```java
@Bean
public DispatchableService exampleService(ObjectProvider<RestClient> restClientProvider) {
    return new ExampleService(restClientProvider.getIfAvailable());
}
```

Quirks:

- If a required dispatcher bean is missing, dispatcher startup fails.
- The dispatcher `RestClient` is primary. Use `@Qualifier` only when intentionally selecting a different custom `RestClient`.
- Keep dependencies on dispatcher internals minimal. Prefer API abstractions where possible.

For HTTP calls in Spring Boot 4, prefer `RestClient` for blocking calls and `WebClient` for reactive/streaming calls. Avoid new `RestTemplate` usage except for old compatibility code.

## Deployment

Preferred layout:

```text
<deployment-directory>/
  service-dispatcher-app.jar
  loader.properties
  plugins/
    example-plugin-1.0.0.jar
```

`loader.properties`:

```properties
loader.path=plugins
```

Start from `<deployment-directory>/`:

```bash
java -jar service-dispatcher-app.jar
```

Alternative:

```bash
java -Dloader.path=plugins -jar service-dispatcher-app.jar
```

The core app must be packaged with Spring Boot `PropertiesLauncher`, typically with:

```xml
<configuration>
    <layout>ZIP</layout>
</configuration>
```

This setting belongs in the dispatcher app, not in the plugin.

## Dependency Quirks

This plugin model does not isolate dependencies. All plugin JARs and dispatcher dependencies share the startup classpath.

Consider:

- Put plugin-specific dependency JARs in `plugins/` if they are not already in the dispatcher.
- Avoid two plugins needing incompatible versions of the same library.
- Do not assume per-plugin classloader isolation.
- A missing plugin dependency can break dispatcher startup.
- A plugin should not bring another copy of the dispatcher API with a conflicting version.

If dependency isolation, runtime install/uninstall, or per-plugin lifecycle becomes a hard requirement, evaluate PF4J or external worker services instead of this classpath model.

## Testing Checklist

Add focused tests for every plugin:

- Auto-configuration starts with `ApplicationContextRunner`.
- All expected `DispatchableService` beans are registered.
- Service names are exact and unique.
- Each service returns `BridgeResponse.ok(message)` for a valid payload.
- Optional data behavior is covered when a service supports it.
- Each service returns `BridgeResponse.error(...)` for invalid payloads.
- DTO conversion and normalization are covered.
- Optional config conditions are covered, especially enabled/disabled cases.
- The final artifact contains `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`.

Example auto-config test:

```java
class ExamplePluginAutoConfigurationTest {

    private final ApplicationContextRunner contextRunner =
        new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ExamplePluginAutoConfiguration.class));

    @Test
    void registersServices() {
        contextRunner.run(context -> {
            Map<String, DispatchableService> services =
                context.getBeansOfType(DispatchableService.class);

            assertThat(services.values())
                .extracting(DispatchableService::serviceName)
                .containsExactlyInAnyOrder("EXAMPLE_SERVICE", "ANOTHER_EXAMPLE_SERVICE");
        });
    }
}
```

## Operational Checklist

Before shipping a plugin:

- Build with `mvn clean package`.
- Confirm Java release is 17.
- Confirm the JAR is not executable/repackaged.
- Copy the JAR, and any required dependency JARs, to `<deployment-directory>/plugins/`.
- Restart the dispatcher.
- Call `GET /service-dispatcher/services`.
- Confirm service names are present.
- Call each service with at least one valid and one invalid payload.
- Check startup logs for auto-configuration, duplicate service names, and missing dependencies.

Remember:

- Removing the plugin JAR removes the service beans after restart.
- Adding or removing JARs requires restart.
- Plugin code is trusted code running with dispatcher privileges.
- This is simple startup extensibility, not a security boundary and not a hot plugin runtime.
