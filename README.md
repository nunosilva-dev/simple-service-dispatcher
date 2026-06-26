# service-dispatcher

`service-dispatcher` is a generic HTTP dispatcher for startup-time service plugins. Any HTTP client can call it, including RPG on IBM i, but the dispatcher is not RPG-specific.

The main request flow is:

```text
HTTP client
  -> POST /service-dispatcher/dispatch
  -> generic controller
  -> service registry
  -> matching DispatchableService bean
```

The controller never knows concrete service implementations. Real business services live in separate service-bundle projects and are loaded only when their JARs are present on the runtime classpath.

## Modules

```text
service-dispatcher-api
  Plain Java JAR containing the shared API for the app and service bundles.

service-dispatcher-app
  Spring Boot executable application containing controllers, registry, DTOs,
  error handling, service listing, and health endpoints.
```

## Dispatch Request

Send dispatch calls to `POST /service-dispatcher/dispatch`:

```json
{
  "service": "EXAMPLE_SERVICE_NAME",
  "payload": {
    "field1": "value1"
  }
}
```

The `service` field is normalized with trim plus uppercase before lookup. Missing or null `payload` is treated as an empty JSON object.

## Dispatch Response

Successful services return:

```json
{
  "status": "OK",
  "data": {}
}
```

Errors return:

```json
{
  "status": "ERROR",
  "code": "UNKNOWN_SERVICE",
  "message": "No service registered for: EXAMPLE_SERVICE_NAME"
}
```

`UNKNOWN_SERVICE` means no loaded `DispatchableService` bean was registered for that service name. This is expected when the matching service-bundle JAR is not present on the app classpath.

## Service Bundle Integration

A separate service-bundle project should:

1. Depend on `service-dispatcher-api`.
2. Implement one or more `DispatchableService` classes.
3. Register those implementations as Spring beans through auto-configuration.
4. Include this file in the bundle JAR:

```text
META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
```

If the bundle JAR is present as a dependency or runtime classpath JAR, its `DispatchableService` beans are loaded and registered at startup. If the bundle JAR is absent, those beans do not exist and calls to those service names return `UNKNOWN_SERVICE`.

The executable app uses Spring Boot `PropertiesLauncher`, so external service bundles can be loaded from a deployment plugin folder at startup. Create this deployment directory outside the source project when deploying.

Use this deployment layout:

```text
<deployment-directory>/
  service-dispatcher-app.jar
  loader.properties
  plugins/
    *.jar
```

`loader.properties` contains:

```properties
loader.path=plugins
```

Run the JAR from inside the deployment directory so the relative `plugins` path resolves correctly. Do not configure the plugin folder in `application.yml`; Spring reads `application.yml` after the application classpath has already been established.

## Default Outbound REST Client

The app exposes a primary `RestClient` bean for service bundles that need outbound HTTP calls. Service code can inject `RestClient` directly without a qualifier; the dispatcher-provided client is the default autowire candidate. With no configuration, it is a plain client. Deployment-specific settings can add timeouts, extra headers, a custom trust store, or OAuth2 client-credentials authentication. Service bundles should call full URLs.

Example with Azure APIM subscription headers:

```yaml
dispatcher:
  rest-client:
      extra-headers:
        Ocp-Apim-Subscription-Key: ${APIM_SUBSCRIPTION_KEY}
```

Example with a custom trust store:

```yaml
dispatcher:
  rest-client:
      trust-store: file:/opt/certs/client-truststore.p12
      trust-store-password: ${REST_CLIENT_TRUST_STORE_PASSWORD}
```

Example with OAuth2 client credentials:

```yaml
dispatcher:
  rest-client:
      oauth2:
        enabled: true
        token-uri: https://login.example.com/oauth2/token
        client-id: ${REST_CLIENT_CLIENT_ID}
        client-secret: ${REST_CLIENT_CLIENT_SECRET}
        client-authentication-method: client_secret_basic
        scopes:
          - api.read
```

OAuth2 support is for outbound calls made by service bundles through the default `RestClient`; it does not secure the dispatcher inbound endpoints.

## Build

```bash
mvn clean package
```

## Run

```bash
java -jar service-dispatcher-app/target/service-dispatcher-app-1.0.0-SNAPSHOT.jar
```

The app listens on port `8090` by default.

To run with external service-bundle JARs:

```bash
mkdir -p /path/to/deployment/plugins
cp service-dispatcher-app/target/service-dispatcher-app-1.0.0-SNAPSHOT.jar /path/to/deployment/service-dispatcher-app.jar
printf 'loader.path=plugins\n' > /path/to/deployment/loader.properties
cd /path/to/deployment
java -jar service-dispatcher-app.jar
```

Place service-bundle JARs in `<deployment-directory>/plugins/` before startup.

## Health Check

```bash
curl http://localhost:8090/service-dispatcher/actuator/health
```

Expected response:

```json
{
  "status": "UP"
}
```

## Service List

```bash
curl http://localhost:8090/service-dispatcher/services
```

With no service bundles loaded:

```json
{
  "status": "OK",
  "data": {
    "services": []
  }
}
```

## Dispatch With No Plugins

```bash
curl -X POST http://localhost:8090/service-dispatcher/dispatch \
  -H "Content-Type: application/json" \
  -d '{"service":"EXAMPLE_SERVICE_NAME","payload":{}}'
```

Expected response when no plugin is loaded:

```json
{
  "status": "ERROR",
  "code": "UNKNOWN_SERVICE",
  "message": "No service registered for: EXAMPLE_SERVICE_NAME"
}
```
