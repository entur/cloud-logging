# Getting started with gRPC
First remove any preexisting log configuration (i.e. logback.xml) and so on.

Then import the cloud-logging BOM:

<details>
  <summary>Maven BOM coordinates</summary>

Add

```xml
<properties>
    <cloud-logging.version>x.y.z</cloud-logging.version>
</properties>
```

and

```xml
<dependency>
    <groupId>no.entur.logging.cloud</groupId>
    <artifactId>bom</artifactId>
    <version>${cloud-logging.version}</version>
    <type>pom</type>
    <scope>import</scope>    
</dependency>
```

</details>

or

<details>
  <summary>Gradle BOM coordinates</summary>

For

```groovy
ext {
   cloudLoggingVersion = '4.0.x'
}
```

add

```groovy
implementation platform("no.entur.logging.cloud:bom:${cloudLoggingVersion}")
testImplementation platform("no.entur.logging.cloud:bom:${cloudLoggingVersion}")
```
</details>

## Spring Boot starter
Add the spring-boot-starter artifact coordinates to your project.

<details>
  <summary>Maven Spring Boot Starter coordinates</summary>

```xml
<dependency>
    <groupId>no.entur.logging.cloud</groupId>
    <artifactId>spring-boot-starter-gcp-grpc-spring</artifactId>
</dependency>
<dependency>
    <groupId>no.entur.logging.cloud</groupId>
    <artifactId>spring-boot-starter-gcp-grpc-spring-test</artifactId>
    <scope>test</scope>
</dependency>
```

</details>

or

<details>
  <summary>Gradle Spring Boot Starter coordinates</summary>

```groovy
implementation ("no.entur.logging.cloud:spring-boot-starter-gcp-grpc-spring")
testImplementation ("no.entur.logging.cloud:spring-boot-starter-gcp-grpc-spring-test")
```
</details>

Verify configuration by toggling between output modes in a unit test using the `CompositeConsoleOutputControl` class.

### Toggle log output-format during testing

```
try (Closeable c = CompositeConsoleOutputControl.useHumanReadableJsonEncoder()) {
    // your logging here
}
```

Configure log levels via Spring, i.e. `application.properties` like

```
logging.level.root=INFO
logging.level.my.package=WARN
```

### Additional log levels
For additional error levels, try the [DevOpsLogger](../api):

```
DevOpsLogger LOGGER = DevOpsLoggerFactory.getLogger(MyClass.class);

// ... your code here

LOGGER.errorTellMeTomorrow("Error statement");
LOGGER.errorInterruptMyDinner("Critical statement");
LOGGER.errorWakeMeUpRightNow("Alert statement");
```

<details>
  <summary>Maven Logger API coordinates</summary>

```xml
<dependency>
    <groupId>no.entur.logging.cloud</groupId>
    <artifactId>api</artifactId>
</dependency>
```

</details>

or

<details>
  <summary>Gradle Logger API coordinates</summary>

```groovy
implementation ("no.entur.logging.cloud:api")
```
</details>

### Optional: Request-response logging
Import the request-response Spring Boot starters:

<details>
  <summary>Maven Spring Boot Starter coordinates</summary>

```xml
<dependency>
    <groupId>no.entur.logging.cloud</groupId>
    <artifactId>request-response-spring-boot-starter-gcp-grpc-spring</artifactId>
</dependency>
<dependency>
    <groupId>no.entur.logging.cloud</groupId>
    <artifactId>request-response-spring-boot-starter-gcp-grpc-spring-test</artifactId>
    <scope>test</scope>
</dependency>
```

</details>

or

<details>
  <summary>Gradle Spring Boot Starter coordinates</summary>

```groovy
implementation ("no.entur.logging.cloud:request-response-spring-boot-starter-gcp-grpc-spring")
testImplementation ("no.entur.logging.cloud:request-response-spring-boot-starter-gcp-grpc-spring-test")
```
</details>

Please note:

 * GCP `LogEntry` has a hard size limit of 256 KiB. Request/response bodies are truncated at 200 KiB by default to stay safely within this limit, accounting for headers, MDC fields, and other log-framework overhead. Override the default using:
    ```
    entur.logging.request-response.max-body-size=<bytes>
    entur.logging.request-response.max-size=<bytes>
    ```
    See also: [Too long lines](troubleShooting.md#too-long-lines).

Adjust the logger using

```
entur.logging.request-response.logger.level=INFO
entur.logging.request-response.logger.name=no.entur.logging.cloud
```

Set `OrderedGrpcLoggingServerInterceptor` order using

```
entur.logging.request-response.grpc.server.interceptor-order=0
```

also add `RequestResponseGRpcExceptionHandlerInterceptor` error handler before the response logging, so that the response status is logged correctly

```
entur.logging.request-response.grpc.server.exception-handler.interceptor-order=0
```

Optionally also configure the `OrderedGrpcLoggingClientInterceptor` order using

```
entur.logging.request-response.grpc.client.interceptor-order=0
```

Message bodies are converted to JSON on the thread which handles the call. To instead leave the conversion to the encoder, use

```
entur.logging.request-response.grpc.defer-body-mapping-to-encoder=true
```

The body is then converted when the log statement is encoded, which with the starters' appender setup is on the async appender's (single) worker thread. This takes the protobuf-to-JSON conversion off the thread which handles the call. The interceptors keep a reference to the protobuf message until then; see [on-demand logging](#optional-on-demand-logging) for why that is safe. Each body is converted at most once. Capacity is not a concern: one thread converts roughly 200 MB of JSON per second (about 5 µs per KB for typical messages, measured on a developer machine), far more than the log pipeline can ship.

> [!NOTE]
> Whenever bodies are converted later (with on-demand logging, or with `defer-body-mapping-to-encoder=true`), a custom `GrpcPayloadJsonMapper` or body filter
> * might run on another thread than the one which handles the call, so it must not depend on that thread's state, such as the MDC, the gRPC `Context` or other ThreadLocals.
> * must not log while it converts a body. With `defer-body-mapping-to-encoder=true` it runs on the async appender's worker thread, which is the only thread emptying the log queue; logging there while the queue is full would make the worker wait forever for space, and soon every thread which logs would block too, i.e. the application would hang.

Also create your own beans for 

 * `JsonFormat.TypeRegistry`
 * `GrpcStatusMapper`
* `GrpcPayloadJsonMapper` (bodies are only converted later if it implements `isDeferrable(..)`; it must not log while it converts a body later, see the note above)
* `GrpcMetadataJsonMapper`
* `GrpcServerLoggingFilters`
* `GrpcClientLoggingFilters`
* `ProtobufJsonWriterFactory`

to further customize logging.

#### Payload mapper
Request and response payloads are converted from protobuf to JSON by a `GrpcPayloadJsonMapper`. The default is the
`GrpcPayloadJsonMapper` bean, which uses the standard protobuf converter (`JsonFormat`) unless you create your own.

Other mappers can be used per service and/or method, via the `GrpcServerLoggingFilters` and `GrpcClientLoggingFilters` beans.
Plug in your own implementation, or use the included mapper for [protobuf-to-json](https://github.com/entur/protobuf-to-json),
which supports payload filtering:

```java
@Bean
public GrpcServerLoggingFilters grpcServerLoggingFilters(@Qualifier("protobufToJsonGrpcPayloadJsonMapper") GrpcPayloadJsonMapper protobufToJson) {
    return GrpcServerLoggingFilters.newBuilder()
            .classicDefaultLogging()
            .payloadJsonMapperForService(DocumentServiceGrpc.SERVICE_NAME, protobufToJson) // whole service
            .payloadJsonMapperForService(DocumentServiceGrpc.SERVICE_NAME, new MyPayloadJsonMapper(), DocumentServiceGrpc.getListDocumentsMethod()) // single method
            .build();
}
```

The most specific mapper applies: method, service, then default. Use `defaultPayloadJsonMapper(..)` to change the default for the server or client.
If your own mapper is a bean for use with some services or methods only, declare it using `@Bean(defaultCandidate = false)` and inject it by name, as
it otherwise replaces the default mapper. `grpc-status-details` are always written by the `GrpcStatusMapper` bean.

With the protobuf-to-json mapper

 * payloads larger than the max body size are truncated (as valid JSON), rather than omitted
 * out of range timestamps and durations are written as objects, rather than failing

#### Payload filtering
The protobuf-to-json mapper can filter the payloads while writing them:

 * anonymize: keep the structure, but replace every scalar value with `"*"`
 * prune: replace the whole value with `"[removed]"`
 * max string length: truncate long string values

Configure payload filters per service and/or method in the `GrpcServerLoggingFilters` and `GrpcClientLoggingFilters` beans
(programmatically only), independently of which steps are logged:

```java
@Bean
public GrpcServerLoggingFilters grpcServerLoggingFilters(@Qualifier("protobufToJsonGrpcPayloadJsonMapper") GrpcPayloadJsonMapper protobufToJson) {
    GrpcPayloadFilter credentials = GrpcPayloadFilter.newBuilder()
            .withAnonymizeKeys("password", "token") // field names, at any depth
            .build();

    GrpcPayloadFilter documents = GrpcPayloadFilter.newBuilder()
            .withPrunePaths("$.document.content") // JSON paths
            .withMaxStringLength(1024)
            .build();

    return GrpcServerLoggingFilters.newBuilder()
            .classicDefaultLogging()
            .defaultPayloadJsonMapper(protobufToJson) // supports payload filters
            .defaultPayloadFilter(credentials) // all services
            .payloadFilterForService(DocumentServiceGrpc.SERVICE_NAME, documents) // whole service
            .payloadFilterForService(DocumentServiceGrpc.SERVICE_NAME, credentials, DocumentServiceGrpc.getLoginMethod()) // single method
            .payloadFilterForService(DocumentServiceGrpc.SERVICE_NAME, null, documents, Set.of("GetDocument")) // response only
            .build();
}
```

The most specific payload filter applies: method, service, then default. Paths refer to the JSON field names, i.e.
`$.customer.email`, `$.*.email` or `$..email` (any depth).

The application fails to start if a payload filter applies to logged payloads whose mapper does not support payload filters, so that
payloads are never logged unfiltered. To support payload filters in your own mapper, implement `map(message, payloadFilter, bodyFilter)`
and `isPayloadFilterSupported()`.

The protobuf-to-json mapper uses the transcoding writer; on Java 24+, the faster accessor writer can be used via a
`ProtobufJsonWriterFactory` bean:

```java
@Bean
public ProtobufJsonWriterFactory protobufJsonWriterFactory(JsonFormat.TypeRegistry typeRegistry) {
    return filter -> filter.configure(AccessorProtobufJsonWriter.newBuilder()
            .withTypeRegistry(typeRegistry)
            .withMaxSize(204800)
    ).build();
}
```

### Optional: On-demand logging
This feature adjusts the log level for individual gRPC service requests, taking into account actual behaviour.

* increase log level for happy-cases (i.e. WARN or ERROR), otherwise
* reduce log level (i.e. INFO) for
    * unexpected gRPC status codes
    * unexpected log statement levels (i.e. ERROR)
    * unexpectedly long call duration
    * troubleshooting

Import the on-demand Spring Boot starters:

<details>
  <summary>Maven Spring Boot Starter coordinates</summary>

```xml
<dependency>
    <groupId>no.entur.logging.cloud</groupId>
    <artifactId>on-demand-spring-boot-starter-gcp-grpc</artifactId>
</dependency>
```

</details>

or

<details>
  <summary>Gradle Spring Boot Starter coordinates</summary>

```groovy
implementation ("no.entur.logging.cloud:on-demand-spring-boot-starter-gcp-grpc")
```
</details>

While __disabled__ by default, on-demand logging can be enabled using

```
entur.logging.grpc.ondemand.enabled=true
```

Add the `GrpcLoggingScopeContextInterceptor` interceptor to your gRPC services (see [examples](../examples) for guidance on interceptor ordering).

With on-demand logging enabled, message bodies are only converted to JSON for log statements which are actually written, so discarded statements cost very little. A body is converted when the on-demand scope is flushed, on the flushing thread, or by the encoder with `entur.logging.request-response.grpc.defer-body-mapping-to-encoder=true` (see [request-response logging](#optional-request-response-logging)). The scope is flushed before a failing call returns its status, so converting the bodies there adds to that call's response time (about 5 µs per KB of JSON); `defer-body-mapping-to-encoder=true` moves the conversion to the encoder.

Until then, the interceptors keep a reference to the protobuf message. This is safe because generated protobuf messages are immutable (see [Java Generated Code Guide: Messages](https://protobuf.dev/reference/java/java-generated/#message)) and received messages do not share gRPC's read buffer (see [ProtoLiteUtils](https://github.com/grpc/grpc-java/blob/master/protobuf-lite/src/main/java/io/grpc/protobuf/lite/ProtoLiteUtils.java)). Message builders, and messages too large to be logged, are converted right away.

Then configure log levels

```
entur.logging.grpc.ondemand.success.level=warn
entur.logging.grpc.ondemand.failure.level=info
```

where

 * `success`: log level for the happy case
   * cached log statements are discarded
 * `failure`: log level for the unhappy case
   * cached log statements are printed

A `failure` can be triggered by high severity log statements (i.e. warn or error), configured as

```
entur.logging.grpc.ondemand.failure.logger.level=error
```

optionally limited to specific loggers, i.e.

```
entur.logging.grpc.ondemand.failure.logger.name[0]=my.app
entur.logging.grpc.ondemand.failure.logger.name[1]=my.lib
```

There is also a `troubleshoot` variant

```
entur.logging.grpc.ondemand.troubleshoot.level=debug
entur.logging.grpc.ondemand.troubleshoot.grpc.headers[0].name=x-debug-this-request
```

which allows for additional logging in the presence of certain gRPC headers.

## Running applications locally
For 'classic' one-line log output when running a server locally, additionally add the logging test artifacts to the main scope during local execution only.

* Maven: Use profiles
* Gradle: add them to the `developmentOnly` configuration of the Spring Boot Gradle plugin. These dependencies are on the `bootRun` classpath, but are not packaged by `bootJar` (and are not on the test classpath).

<details>
  <summary>Gradle bootRun example</summary>

```groovy
dependencies {
   developmentOnly("no.entur.logging.cloud:request-response-spring-boot-starter-gcp-grpc-spring-test")
   developmentOnly("no.entur.logging.cloud:spring-boot-starter-gcp-grpc-spring-test")
}
```

Then configure desired output by specifying `entur.logging.style`

```
entur.logging.style=humanReadablePlain|humanReadableJson|machineReadableJson
```
</details>

## Opting out
Some included features can be removed by excluding the corresponding artifacts:

* micrometer
  * micrometer
  * micrometer-gcp
* correlation id trace
  * correlation-id-trace-spring-boot-grpc

## Recommended additions
Add `Prometheus` via [io.micrometer:micrometer-registry-prometheus](https://mvnrepository.com/artifact/io.micrometer/micrometer-registry-prometheus).

### Optional: Trace IDs on Prometheus metrics (exemplars)
With `micrometer-registry-prometheus` and a tracer, the trace and span ID of sampled requests can be added to the metrics as [OpenMetrics exemplars](https://prometheus.io/docs/specs/om/open_metrics_spec/#exemplars). In Grafana, each exemplar is a dot on a latency panel that links to its trace.

This is for applications traced by the OpenTelemetry Java agent. No extra dependency is needed: this library reads the current span from the agent when it's attached, and doesn't depend on OpenTelemetry. Applications using Micrometer Tracing with a bridge (such as `micrometer-tracing-bridge-otel`) already get exemplars from Spring Boot.

Enable it with

```
entur.logging.prometheus.exemplars.enabled=true
```

How it works:

 * This library registers a `SpanContext` that reads the current span from the agent. It replaces Spring Boot's own, which only reads Micrometer Tracing and so gives no exemplars with the agent (for example when `micrometer-tracing` is on the classpath without a bridge).
 * Only sampled spans become exemplars, and only the OpenMetrics format shows them (Prometheus asks for it first). Requests that aren't traced, such as `/actuator/**` with `otel-noise-filter`, get none.
 * No histogram buckets are needed: timers such as `http.server.requests` get an exemplar on their `_count` line. Show them on an average-latency panel (`rate(..._sum) / rate(..._count)`) with Exemplars turned on. If you enable `management.metrics.distribution.percentiles-histogram`, the buckets get exemplars too.
 * Counters touched during a request (for example `logback_events_total`) also get exemplars.
 * Nothing happens without `micrometer-registry-prometheus`, without the agent, or when the application has its own `SpanContext` bean.

Prometheus only keeps exemplars when it runs with `--enable-feature=exemplar-storage`; otherwise it ignores them.

## Troubleshooting

### request-response logging not working
Did you import the relevant artifacts? Both the main and test artifacts must be added.

### on-demand logging not working
Did you import the relevant artifact?

The feature is disabled by default; set the following property to enable it:

```
entur.logging.grpc.ondemand.enabled=true
```

Also verify that the `GrpcLoggingScopeContextInterceptor` interceptor is registered for your gRPC service.

