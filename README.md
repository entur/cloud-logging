[![Maven Central](https://img.shields.io/maven-central/v/no.entur.logging.cloud/api.svg)](https://mvnrepository.com/artifact/no.entur.logging.cloud)

# cloud-logging
Logging libraries for JVM applications. Goals

 * make developers more productive when developing and maintaining applications
 * keep cloud logging costs within reason
 * help comply with privacy constraints for logging

Features:

 * SLF4J `Logger`-wrapper for additional error levels
 * Plug and play logging scheme
   * Main scope (for production):
     * Machine-readable JSON
   * Test scope (for local development). Log output can be toggled at runtime:
     * Human-readable 'classic' (one-line + ANSI colors, enabled by default), or
     * Human-readable JSON (pretty-printed + ANSI colored), or
     * Machine-readable JSON (single line)
 * Request-response-logging
     * Logbook style output (i.e. inlined in JSON log statements)
     * Additional ANSI coloring for test scope
 * Selective 'on-demand' logging for unexpected web server behaviour
     * capture full logs for problematic requests (i.e. not only WARN or ERROR, but also all sibling INFO log statements). Triggers:
        * HTTP status code
        * Log level (i.e. if ERROR logged, also log sibling INFO statements)
        * Call duration
        * Header present
        * Manual signalling
     * reduce cost of logging considerably
 * Unit testing
   * Always assert against machine-readable JSON 'under the hood', regardless what is printed to console during local development
   * Supported frameworks
     * JUnit 5
 * Correlation-id tracing

This library is mostly based on

 * SLF4J 2
 * Logback + Logback logstash
 * GRPC
   * Spring GRPC
 * [Logbook](https://github.com/zalando/logbook)

Supported web technologies are:

 * Spring web
 * Spring + gRPC

Supported cloud:

 * GCP (Stackdriver)

# License
[European Union Public Licence v1.2](https://eupl.eu/).

# Usage

## Overview
This project contains Spring boot starters which allows for property-based configuration:

 * base configuration (required)
 * request-response-logging (optional)
 * on-demand-logging (optional)

Each Spring Boot starter has a corresponding Spring Boot test starter. The Spring boot test starters enhance the developer experience during local development. 

The above starters are implemented in two flavours:

 * Servlet-based web
 * Netty-based gRPC

## Spring Boot compatibility matrix

 * [5.x](https://github.com/entur/cloud-logging/tree/5.x): Spring Boot 3.5.x
 * [6.x](https://github.com/entur/cloud-logging/tree/6.x): Spring Boot 4.0.x
 * 7.x (latest): Spring Boot 4.1.x

## Getting started
See [Getting started with gRPC](guides/gRPC.md) or [Getting started with servlet-based web](guides/web.md). Alternatively, go directly to the [examples](examples).

See also [troubleshooting](guides/troubleShooting.md).

## AI agents: compact test logging
When an AI agent runs the tests, `-Dentur.logging.ai.enabled=true` writes the test logging to a compact, grep-friendly file (plus a full file for drill-down, and a summary of the failed tests which points to their log lines) instead of the console, which saves the agent's context and tokens.
This is opt-in: add `spring-boot-starter-gcp-ai-test` to the test classpath, see [adding it to a project](test/test-logback-ai/README.md#adding-it-to-a-project); without it the property changes nothing.
See [AI mode](test/test-logback-ai/AI-MODE.md) for the details and the [instructions to add to your AGENTS.md / CLAUDE.md](test/test-logback-ai/README.md#paste-into-your-project-agentsmd--claudemd) (including the Gradle setup).
To see the exact JSON the servers log instead, run the tests with `-Dentur.logging.style=machineReadableJson`, see [Console output as on the servers](test/test-logback/README.md#console-output-as-on-the-servers).

# Roadmap

 * Replace the correlation-id tracing artifacts with standardized modern equivalents, i.e. span id and so on.
 * Better define and tune request-response logging JSON format
    * Add support for other text formats
    
# See also

 * [logback-logstash-syntax-highlighting-decorators](https://github.com/entur/logback-logstash-syntax-highlighting-decorators)



