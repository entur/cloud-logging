# Getting started with servlet-based web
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
   cloudLoggingVersion = 'x.y.z'
}
```

add

```groovy
implementation platform("no.entur.logging.cloud:bom:${cloudLoggingVersion}")
testImplementation platform("no.entur.logging.cloud:bom:${cloudLoggingVersion}")
```
</details>

Please note that features below must be individually added __via artifact import__.

## Spring Boot starter
Add the spring-boot-starter artifact coordinates to your project.

<details>
  <summary>Maven Spring Boot Starter coordinates</summary>

```xml
<!-- both must be added -->
<dependency>
    <groupId>no.entur.logging.cloud</groupId>
    <artifactId>spring-boot-starter-gcp-web</artifactId>
</dependency>
<dependency>
    <groupId>no.entur.logging.cloud</groupId>
    <artifactId>spring-boot-starter-gcp-web-test</artifactId>
    <scope>test</scope>
</dependency>
```

</details>

or

<details>
  <summary>Gradle Spring Boot Starter coordinates</summary>

```groovy
// both must be added
implementation ("no.entur.logging.cloud:spring-boot-starter-gcp-web")
testImplementation ("no.entur.logging.cloud:spring-boot-starter-gcp-web-test")
```
</details>

Configure log levels via Spring, i.e. `application.properties` like

```
logging.level.root=INFO
logging.level.my.package=WARN
```

### Optional: Request-response logging 
Import the request-response Spring Boot starters:

<details>
  <summary>Maven Spring Boot Starter coordinates</summary>

```xml
<!-- both must be added -->
<dependency>
    <groupId>no.entur.logging.cloud</groupId>
    <artifactId>request-response-spring-boot-starter-gcp-web</artifactId>
</dependency>
<dependency>
    <groupId>no.entur.logging.cloud</groupId>
    <artifactId>request-response-spring-boot-starter-gcp-web-test</artifactId>
    <scope>test</scope>
</dependency>
```

</details>

or

<details>
  <summary>Gradle Spring Boot Starter coordinates</summary>

```groovy
// both must be added
implementation ("no.entur.logging.cloud:request-response-spring-boot-starter-gcp-web")
testImplementation ("no.entur.logging.cloud:request-response-spring-boot-starter-gcp-web-test")
```
</details>

Please note:

 * Logging invalid JSON or making too long log statements might have unexpected consequences for fluentbit handling in GCP kubernetes.
 * For request-response-logging, this library assumes that locally produced JSON has valid syntax and is without pretty-printing. 
    * This assumption is made so to avoid the processing overhead of unnecessarily parsing JSON documents known to be valid.
    * If this assumption for some reason does not hold, use a BodyFilter to compensate.
 * GCP `LogEntry` has a hard size limit of 256 KiB. Request/response bodies are truncated at 200 KiB by default to stay safely within this limit, accounting for headers, MDC fields, and other log-framework overhead. Override the default using:
    ```
    entur.logging.request-response.max-body-size=<bytes>
    entur.logging.request-response.max-size=<bytes>
    ```
    See also: [Too long lines](troubleShooting.md#too-long-lines).

Some Logbook excludes ([actuator, openapi](https://github.com/entur/cloud-logging/blob/main/request-response/logbook-spring-boot-autoconfigure/src/main/java/no/entur/logging/cloud/spring/logbook/LogbookLoggingAutoConfiguration.java)) are included by default. They only apply to incoming requests, i.e. calls to the application's own `/actuator/health`. Outgoing requests made by the application, for example calls to another service's actuator or OpenAPI endpoints, are still logged. Disable the default excludes using

```
entur.logging.request-response.logbook.default-excludes=false
```

Add more excludes using Logbook's predicates, either for both directions or for incoming (server) or outgoing (client) requests only:

```yml
logbook:
  predicate:     # incoming and outgoing requests
    exclude:
      - path: /too/much/data/here
  server:        # incoming requests only
    predicate:
      exclude:
        - path: /internal/**
          methods: [GET]
  client:        # outgoing requests only
    predicate:
      exclude:
        - path: /other/service/status
```

The older `logbook.exclude` list (a list of paths) still works, but is deprecated by Logbook. It applies to both incoming and outgoing requests.

The HTTP headers `Authorization`, `Cookie`, `Set-Cookie` and `X-CSRF-Token` are always obfuscated. Headers listed in `logbook.obfuscate.headers` are obfuscated in addition to these:

```yml
logbook:
  obfuscate:
    headers:
      - X-Api-Key
```

To change the default headers, provide your own `org.zalando.logbook.HeaderFilter` bean.

See [Logbook](https://github.com/zalando/logbook) for additional configuration options.

<details>
  <summary>Adjust request-response message.</summary>
By default the protocol + host is included in the request-response message: 

```
GET https://may.app.host/v1/ticket-distribution-groups?orderId=eq%3AG3TUR9&page=1
...
200 OK https://may.app.host/v1/ticket-distribution-groups?orderId=eq%3AG3HUR9&page=1 (in 50 ms)
```

this can be simplified to

```
GET /v1/ticket-distribution-groups
...
200 GET /v1/ticket-distribution-groups (in 50 ms)
```

Incoming calls:

```yml
entur:
  logging:
    request-response:
      format:
        server:
          message:
            scheme: false
            host: false
            port: false
            path: false
            query: false
```

and/or for outgoing calls:

```yml
entur:
  logging:
    request-response:
      format:
        client:
          message:
            scheme: false
            host: false
            port: false
            path: false
            query: false
```

</details>

<details>
  <summary>Adjust request-response logger name.</summary>
```
entur.logging.request-response.logger.level=INFO
entur.logging.request-response.logger.name=no.entur.logging.cloud
```
</details>

### Optional: On-demand logging
This feature adjusts the log level for individual web server requests, taking into account actual behaviour. 

 * increase log level for happy-cases (i.e. WARN or ERROR), otherwise  
 * reduce log level (i.e. INFO) for
   * unexpected HTTP response codes
   * unexpected log statement levels (i.e. ERROR)
   * unexpectedly long call duration
   * troubleshooting

Import the on-demand Spring Boot starters:

<details>
  <summary>Maven Spring Boot Starter coordinates</summary>

```xml
<dependency>
    <groupId>no.entur.logging.cloud</groupId>
    <artifactId>on-demand-spring-boot-starter-gcp-web</artifactId>
</dependency>
```

</details>

or

<details>
  <summary>Gradle Spring Boot Starter coordinates</summary>

```groovy
implementation ("no.entur.logging.cloud:on-demand-spring-boot-starter-gcp-web")
```
</details>

While __disabled__ by default, on-demand logging can be enabled using

```
entur.logging.http.ondemand.enabled=true
```

Set the servlet order and pattern (defaults):

```
entur.logging.http.ondemand.filter-order=-2147483648
entur.logging.http.ondemand.filter-url-patterns=/*
```

Then configure log levels

```
entur.logging.http.ondemand.success.level=warn
entur.logging.http.ondemand.failure.level=info
```

where 

 * `success`: log level for the happy case 
   * cached log statements are discarded 
 * `failure`: log level for the unhappy case
   * cached log statements are printed

A `failure` can be triggered by

 * HTTP status codes
 * High severity log statements (i.e. warn or error) 

configured as by

``` 
entur.logging.http.ondemand.failure.http.status-code.equalOrHigherThan=400
# or
entur.logging.http.ondemand.failure.http.status-code.equal-to=404,405
# or
entur.logging.http.ondemand.failure.http.status-code.not-equal-to=200,201
```

and/or by log level severity

``` 
entur.logging.http.ondemand.failure.logger.level=error
```

optionally limited to specific loggers, i.e.

```
entur.logging.http.ondemand.failure.logger.name[0]=my.app
entur.logging.http.ondemand.failure.logger.name[1]=my.lib
```

There is also a `troubleshoot` variant

```
entur.logging.http.ondemand.troubleshoot.level=debug
entur.logging.http.ondemand.troubleshoot.http.headers[0].name=x-debug-this-request
```

which allows for additional logging in the presence of certain HTTP headers.

### Toggle log output-format during testing
Toggling between output modes in a unit test:

```
try (Closeable c = CompositeConsoleOutputControl.useHumanReadableJsonEncoder()) {
    // your logging here
}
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

### gRPC client MDC support
To forward correlation id + add MDC-style context to log statements within gRPC interceptors (via `Scope`), add artifacts

<details>
  <summary>Maven gRPC MDC coordinates</summary>

```xml
<dependency>
    <groupId>no.entur.logging.cloud</groupId>
    <artifactId>correlation-id-trace-grpc-netty</artifactId>
</dependency>
<dependency>
    <groupId>no.entur.logging.cloud</groupId>
    <artifactId>spring-boot-autoconfigure-gcp-grpc-mdc</artifactId>
</dependency>
```

</details>

or

<details>
  <summary>Gradle gRPC MDC coordinates</summary>

```groovy
implementation ("no.entur.logging.cloud:correlation-id-trace-grpc-netty")
implementation ("no.entur.logging.cloud:spring-boot-autoconfigure-gcp-grpc-mdc")
```
</details>

and

* use the `CopyCorrelationIdFromGrpcMdcContextToRequestClientInterceptor` client interceptor,
* wrap the call(s) in a `GrpcMdcContext` (or `CorrelationIdGrpcMdcContext`).

These artifacts do not include a gRPC transport. If your application does not already have one, add it yourself, for example `io.grpc:grpc-netty` or `io.grpc:grpc-netty-shaded`.


### Running applications locally
For 'classic' one-line log output when running a server locally, additionally add the logging test artifacts to the main scope during local execution only.

* Maven: Use profiles
* Gradle: add them to the `developmentOnly` configuration of the Spring Boot Gradle plugin. These dependencies are on the `bootRun` classpath, but are not packaged by `bootJar` (and are not on the test classpath).

<details>
  <summary>Gradle bootRun example</summary>

```groovy
dependencies {
   developmentOnly("no.entur.logging.cloud:request-response-spring-boot-starter-gcp-web-test")
   developmentOnly("no.entur.logging.cloud:spring-boot-starter-gcp-web-test")
}
```

Then configure desired output by specifying `entur.logging.style`

```
entur.logging.style=humanReadablePlain|humanReadableJson|machineReadableJson
```

In tests, `-Dentur.logging.style=machineReadableJson` on the command line gives the servers' JSON output on the console, see [Console output as on the servers](../test/test-logback/README.md#console-output-as-on-the-servers).

</details>


### Recommended additions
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
entur.logging.http.ondemand.enabled=true
```


