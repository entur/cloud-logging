# logback test
Composite appender with room for three encoders.

# human-readable (for local development)
The first two encoders are for printing to console:

- 'classic' one-line logging
  - color coded
- 'friendly' JSON logging
  - pretty-printed,
  - color coded, and
  - with fewer default fields

# machine-readable (for unit testing)
The last encoder is for unit testing of logging, i.e. machine-readable JSON output.

## Known issues
Can not yet assert against MDC fields set in gRPC MDC context.

When using an async appender, there is a race condition for in-flight log events when switching from one encoder to another.

# Console output as on the servers
`-Dentur.logging.style=machineReadableJson` switches the console to the output of the servers: one JSON object per line, with the
encoder settings and request-response sinks used in production (no pretty-printing or colours). This shows what Cloud Logging
receives, for example to check the fields of a log statement:

```
./gradlew test --rerun -Dentur.logging.style=machineReadableJson
```

The other values are `humanReadablePlain` (the default) and `humanReadableJson`. It is the Spring property read by `LoggingStyleAutoConfiguration`,
so it can also be set in `application.properties` or with `@TestPropertySource`. On the command line, Gradle projects must forward it to the
`test` task (see [Forwarding `-D` properties to the tests](#forwarding--d-properties-to-the-tests)); Maven Surefire/Failsafe forward `-D` properties.

- It applies when the first Spring context of the test JVM starts, and from then on for the whole JVM. Lines logged before that (Spring Boot start-up,
  tests without a Spring context which run first) are human-readable.
- Code which switches the output (`CompositeConsoleOutputControl.useHumanReadableJsonEncoder()` and so on) still does so within its block.
- The test starters set a few framework loggers (Tomcat, Jetty, Hibernate Validator, ...) to WARN or ERROR, which the servers do not.
  `serviceContext` is filled from the `HOSTNAME` environment variable, so it is the local host name.
- On the console, Gradle only shows the lines logged after the last test (at JVM exit); with `testLogging.showStandardStreams` (and
  without `-q`) it shows all of them, but indented. The lines as written are in the test reports; this prints the JSON lines: `sed -n 's/^  <system-out><!\[CDATA\[{/{/; /^{"/p' build/test-results/test/*.xml`
- [AI mode](../test-logback-ai/README.md) (`entur.logging.ai.enabled=true`) writes nothing to the console, so do not combine the two.

## Forwarding `-D` properties to the tests
**Maven:** nothing to configure; Surefire/Failsafe pass `-D` user properties on to the forked test JVM.

**Gradle:** forward all `entur.logging.*` system properties (`entur.logging.style` and the AI-mode properties) to the forked test JVMs (Gradle 7.5 or later):

```groovy
test {
    systemProperties providers.systemPropertiesPrefixedBy('entur.logging.').get()
}
```

Kotlin DSL: `tasks.test { systemProperties(providers.systemPropertiesPrefixedBy("entur.logging.").get()) }`.

# AI mode
Compact log files instead of console output, for AI agents running the tests, is opt-in: see [AI mode](../test-logback-ai/README.md).
