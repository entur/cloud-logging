package no.entur.logging.cloud.logbook.ondemand;

import no.entur.logging.cloud.logbook.*;
import no.entur.logging.cloud.logbook.ondemand.state.HttpMessageStateSupplier;
import no.entur.logging.cloud.logbook.ondemand.state.RequestHttpMessageStateSupplierSource;
import no.entur.logging.cloud.logbook.ondemand.state.ResponseHttpMessageStateSupplierSource;
import org.slf4j.Marker;
import org.zalando.logbook.*;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;

/**
 *
 * Sink which delays processes body (checking well-formed + filter on size)
 * until it is time to write the log statement(s).
 *
 */

public class OndemandLogLevelLogstashLogbackSink extends AbstractOndemandLogLevelLogstashLogbackSink {

    public static BuilderAsync newBuilder() {
        return new BuilderAsync();
    }

    public static class BuilderAsync extends AbstractOndemandSinkBuilder<BuilderAsync, BuilderAsync> {

        public OndemandLogLevelLogstashLogbackSink build() {
            if (maxBodySize == -1) {
                throw new IllegalStateException("Expected max body size");
            }
            if (maxSize == -1) {
                throw new IllegalStateException("Expected max size");
            }
            if (logger == null) {
                throw new IllegalStateException("Expected logger");
            }
            if (level == null) {
                throw new IllegalStateException("Expected log level");
            }
            if (jsonMapper == null) {
                jsonMapper = JsonMapper.builder().build();
            }
            if (remoteHttpMessageContextSupplier == null) {
                remoteHttpMessageContextSupplier = new DefaultRemoteHttpMessageContextSupplier();
            }
            return new OndemandLogLevelLogstashLogbackSink(loggerToBiConsumer(), logEnabledToBooleanSupplier(),
                    jsonMapper, requestBodyWellformedDecisionSupplier, responseBodyWellformedDecisionSupplier,
                    maxBodySize, maxSize, remoteHttpMessageContextSupplier, server, client);
        }
    }

    public OndemandLogLevelLogstashLogbackSink(BiConsumer<Marker, String> logConsumer, BooleanSupplier logLevelEnabled,
                                               JsonMapper jsonMapper, RequestHttpMessageStateSupplierSource requestHttpMessageStateSupplierSource,
            ResponseHttpMessageStateSupplierSource responseHttpMessageStateSupplierSource, int maxBodySize, int maxSize,
            RemoteHttpMessageContextSupplier remoteHttpMessageContextSupplier, MessageComposer server,
            MessageComposer client) {
        super(logConsumer, logLevelEnabled, jsonMapper, requestHttpMessageStateSupplierSource,
                responseHttpMessageStateSupplierSource, maxBodySize, maxSize, remoteHttpMessageContextSupplier, server,
                client);
    }

    public RequestResponseSingleFieldAppendingMarker createRequestMarker(HttpRequest request) {
        HttpMessageBodyWriter writer = EmptyHttpMessageBodyWriter.INSTANCE;

        int truncated = -1;
        if (ContentType.isJsonMediaType(request.getContentType())) {
            try {
                byte[] body = request.getBody();
                if (body != null && body.length > 0) {
                    if (!AbstractLogLevelLogstashLogbackSink.smellsLikeJson(body)) {
                        // as the eager sink: a body which is not a JSON object or array (for example plain text with a JSON
                        // media type) is written as a string, as written raw it could make the log line invalid JSON
                        if (body.length > maxBodySize) {
                            truncated = body.length - maxBodySize;
                        }
                        writer = new StringHttpMessageBodyWriter(new String(body, 0, Math.min(body.length, maxBodySize), StandardCharsets.UTF_8));
                    } else if (request.getOrigin() == Origin.LOCAL) {
                        // trust our own data to be wellformed and not pretty-printed
                        if (body.length <= maxBodySize) {
                            writer = new LocalHttpMessageBodyWriter(body);
                        } else {
                            truncated = body.length - maxBodySize;
                            writer = new MaxSizeLocalHttpMessageBodyWriter(jsonMapper, body, maxBodySize);
                        }
                    } else {
                        boolean verify = remoteHttpMessageContextSupplier.verifyJsonSyntax(request);
                        if (verify) {
                            HttpMessageStateSupplier httpMessageStateSupplier = requestHttpMessageStateSupplierSource
                                    .get();
                            if (body.length <= maxBodySize) {
                                writer = new RemoteHttpMessageBodyWriter(jsonMapper, body, httpMessageStateSupplier);
                            } else {
                                truncated = body.length - maxBodySize;
                                writer = new MaxSizeRemoteHttpMessageBodyWriter(jsonMapper, body, maxBodySize,
                                        httpMessageStateSupplier);
                            }
                        } else {
                            // trust contents is well formed
                            if (body.length <= maxBodySize) {
                                writer = new LocalHttpMessageBodyWriter(body);
                            } else {
                                truncated = body.length - maxBodySize;
                                writer = new MaxSizeLocalHttpMessageBodyWriter(jsonMapper, body, maxBodySize);
                            }
                        }
                    }
                }
            } catch (Exception e) {
                // ignore
            }
        } else if (AbstractLogLevelLogstashLogbackSink.isXmlMediaType(request.getContentType())) {
            try {
                String bodyAsString = request.getBodyAsString();
                if (bodyAsString != null && bodyAsString.length() > 0) {
                    if (bodyAsString.length() > maxBodySize) {
                        truncated = bodyAsString.length() - maxBodySize;

                        String truncatedString = bodyAsString.substring(0, maxBodySize);
                        writer = new StringHttpMessageBodyWriter(truncatedString);
                    } else {
                        writer = new StringHttpMessageBodyWriter(bodyAsString);
                    }
                }
            } catch (Exception e) {
                // ignore
            }
        }

        return new RequestOndemandSingleFieldAppendingMarker(request, writer, truncated);
    }

    public RequestResponseSingleFieldAppendingMarker createResponseMarker(Correlation correlation, HttpResponse response) {

        HttpMessageBodyWriter writer = EmptyHttpMessageBodyWriter.INSTANCE;

        int truncated = -1;
        if (ContentType.isJsonMediaType(response.getContentType())) {
            try {
                byte[] body = response.getBody();
                if (body != null && body.length > 0) {
                    if (!AbstractLogLevelLogstashLogbackSink.smellsLikeJson(body)) {
                        // as the eager sink: a body which is not a JSON object or array (for example plain text with a JSON
                        // media type) is written as a string, as written raw it could make the log line invalid JSON
                        if (body.length > maxBodySize) {
                            truncated = body.length - maxBodySize;
                        }
                        writer = new StringHttpMessageBodyWriter(new String(body, 0, Math.min(body.length, maxBodySize), StandardCharsets.UTF_8));
                    } else if (response.getOrigin() == Origin.LOCAL) {
                        // trust our own data to be wellformed and not pretty-printed
                        if (body.length <= maxBodySize) {
                            writer = new LocalHttpMessageBodyWriter(body);
                        } else {
                            truncated = body.length - maxBodySize;
                            writer = new MaxSizeLocalHttpMessageBodyWriter(jsonMapper, body, maxBodySize);
                        }
                    } else {
                        boolean verify = remoteHttpMessageContextSupplier.verifyJsonSyntax(response);
                        if (verify) {
                            HttpMessageStateSupplier httpMessageStateSupplier = responseHttpMessageStateSupplierSource
                                    .get();
                            if (body.length <= maxBodySize) {
                                writer = new RemoteHttpMessageBodyWriter(jsonMapper, body, httpMessageStateSupplier);
                            } else {
                                truncated = body.length - maxBodySize;
                                writer = new MaxSizeRemoteHttpMessageBodyWriter(jsonMapper, body, maxBodySize,
                                        httpMessageStateSupplier);
                            }
                        } else {
                            // trust contents is well formed
                            if (body.length <= maxBodySize) {
                                writer = new LocalHttpMessageBodyWriter(body);
                            } else {
                                truncated = body.length - maxBodySize;
                                writer = new MaxSizeLocalHttpMessageBodyWriter(jsonMapper, body, maxBodySize);
                            }
                        }
                    }
                }
            } catch (Exception e) {
                // ignore
            }
        } else if (AbstractLogLevelLogstashLogbackSink.isXmlMediaType(response.getContentType())) {
            try {
                String bodyAsString = response.getBodyAsString();
                if (bodyAsString != null && bodyAsString.length() > 0) {
                    if (bodyAsString.length() > maxBodySize) {
                        truncated = bodyAsString.length() - maxBodySize;

                        String truncatedString = bodyAsString.substring(0, maxBodySize);
                        writer = new StringHttpMessageBodyWriter(truncatedString);
                    } else {
                        writer = new StringHttpMessageBodyWriter(bodyAsString);
                    }
                }
            } catch (Exception e) {
                // ignore
            }
        }

        return new ResponseOndemandSingleFieldAppendingMarker(response, correlation.getDuration(), writer, truncated);
    }

}
