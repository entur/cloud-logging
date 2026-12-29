package no.entur.logging.cloud.rr.grpc.filter;

import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonMapper;

public class GrpcLogFilter {

    public static GrpcLogFilter FULL = GrpcLogFilter.newBuilder()
            .withConnect()
            .withRequest()
            .withResponse()
            .withDisconnect()
            .build();

    public static GrpcLogFilter REQUEST_RESPONSE = GrpcLogFilter.newBuilder()
            .withRequest()
            .withResponse()
            .build();

    public static GrpcLogFilter REQUEST_SUMMARY = GrpcLogFilter.newBuilder()
            .withRequest()
            .withDisconnect()
            .build();

    public static GrpcLogFilter SUMMARY = GrpcLogFilter.newBuilder()
            .withDisconnect()
            .build();

    public static GrpcLogFilter NONE = GrpcLogFilter.newBuilder().build();

    public static Builder newBuilder() {
        return new Builder();
    }

    public static class Builder {

        protected boolean connect;
        protected boolean disconnect;

        protected boolean request;
        protected boolean response;

        protected GrpcMetadataFilter requestMetadataFilter;
        protected GrpcMetadataFilter responseMetadataFilter;

        protected GrpcBodyFilter requestBodyFilter;
        protected GrpcBodyFilter responseBodyFilter;

        public Builder withConnect() {
            this.connect = true;
            return this;
        }

        public Builder withDisconnect() {
            this.disconnect = true;
            return this;
        }

        public Builder withRequest() {
            this.request = true;
            return this;
        }

        public Builder withResponse() {
            this.response = true;
            return this;
        }

        public Builder withRequestMetadataFilter(GrpcMetadataFilter requestMetadataFilter) {
            this.requestMetadataFilter = requestMetadataFilter;
            return this;
        }

        public Builder withResponseMetadataFilter(GrpcMetadataFilter responseMetadataFilter) {
            this.responseMetadataFilter = responseMetadataFilter;
            return this;
        }

        public Builder withRequestBodyFilter(GrpcBodyFilter requestBodyFilter) {
            this.requestBodyFilter = requestBodyFilter;
            return this;
        }

        public Builder withResponseBodyFilter(GrpcBodyFilter responseBodyFilter) {
            this.responseBodyFilter = responseBodyFilter;
            return this;
        }

        public GrpcLogFilter build() {
            if(requestMetadataFilter == null) {
                requestMetadataFilter = DefaultGrpcMetadataFilter.getInstance();
            }
            if(responseMetadataFilter == null) {
                responseMetadataFilter = DefaultGrpcMetadataFilter.getInstance();
            }
            if(requestBodyFilter == null) {
                requestBodyFilter = NoneGrpcBodyFilter.getInstance();
            }
            if(responseBodyFilter == null) {
                responseBodyFilter = NoneGrpcBodyFilter.getInstance();
            }

            return new GrpcLogFilter(connect, disconnect, request, response, requestMetadataFilter, responseMetadataFilter, requestBodyFilter, responseBodyFilter);
        }
    }


    protected final boolean connect;
    protected final boolean disconnect;

    protected final boolean request;
    protected final boolean response;

    protected final GrpcMetadataFilter requestMetadataFilter;
    protected final GrpcMetadataFilter responseMetadataFilter;

    protected final GrpcBodyFilter requestBodyFilter;
    protected final GrpcBodyFilter responseBodyFilter;

    protected final GrpcPayloadFilter requestPayloadFilter;
    protected final GrpcPayloadFilter responsePayloadFilter;

    protected final GrpcPayloadJsonMapper payloadJsonMapper;

    public GrpcLogFilter(boolean connect, boolean disconnect, boolean request, boolean response, GrpcMetadataFilter requestMetadataFilter, GrpcMetadataFilter responseMetadataFilter, GrpcBodyFilter requestBodyFilter, GrpcBodyFilter responseBodyFilter) {
        this(connect, disconnect, request, response, requestMetadataFilter, responseMetadataFilter, requestBodyFilter, responseBodyFilter, GrpcPayloadFilter.NONE, GrpcPayloadFilter.NONE, null);
    }

    public GrpcLogFilter(boolean connect, boolean disconnect, boolean request, boolean response, GrpcMetadataFilter requestMetadataFilter, GrpcMetadataFilter responseMetadataFilter, GrpcBodyFilter requestBodyFilter, GrpcBodyFilter responseBodyFilter, GrpcPayloadFilter requestPayloadFilter, GrpcPayloadFilter responsePayloadFilter, GrpcPayloadJsonMapper payloadJsonMapper) {
        this.connect = connect;
        this.disconnect = disconnect;
        this.request = request;
        this.response = response;
        this.requestMetadataFilter = requestMetadataFilter;
        this.responseMetadataFilter = responseMetadataFilter;
        this.requestBodyFilter = requestBodyFilter;
        this.responseBodyFilter = responseBodyFilter;
        this.requestPayloadFilter = requestPayloadFilter;
        this.responsePayloadFilter = responsePayloadFilter;
        this.payloadJsonMapper = payloadJsonMapper;
    }

    /**
     * Copy this filter with other payload filters.
     *
     * @param requestPayloadFilter  request payload filter
     * @param responsePayloadFilter response payload filter
     * @return new filter, or this if the payload filters are the same
     */

    public GrpcLogFilter withPayloadFilters(GrpcPayloadFilter requestPayloadFilter, GrpcPayloadFilter responsePayloadFilter) {
        if (this.requestPayloadFilter.equals(requestPayloadFilter) && this.responsePayloadFilter.equals(responsePayloadFilter)) {
            return this;
        }
        return new GrpcLogFilter(connect, disconnect, request, response, requestMetadataFilter, responseMetadataFilter, requestBodyFilter, responseBodyFilter, requestPayloadFilter, responsePayloadFilter, payloadJsonMapper);
    }

    /**
     * Copy this filter with another payload mapper.
     *
     * @param payloadJsonMapper message to JSON mapper, or null for the mapper of the logging interceptor
     * @return new filter, or this if the mapper is the same
     */

    public GrpcLogFilter withPayloadJsonMapper(GrpcPayloadJsonMapper payloadJsonMapper) {
        if (this.payloadJsonMapper == payloadJsonMapper) {
            return this;
        }
        return new GrpcLogFilter(connect, disconnect, request, response, requestMetadataFilter, responseMetadataFilter, requestBodyFilter, responseBodyFilter, requestPayloadFilter, responsePayloadFilter, payloadJsonMapper);
    }

    public boolean isDisconnect() {
        return disconnect;
    }

    public boolean isConnect() {
        return connect;
    }

    public boolean isRequest() {
        return request;
    }

    public boolean isResponse() {
        return response;
    }

    public boolean isLogging() {
        return connect || disconnect || request || response;
    }

    public GrpcMetadataFilter getRequestMetadataFilter() {
        return requestMetadataFilter;
    }

    public GrpcMetadataFilter getResponseMetadataFilter() {
        return responseMetadataFilter;
    }

    public GrpcBodyFilter getRequestBodyFilter() {
        return requestBodyFilter;
    }

    public GrpcBodyFilter getResponseBodyFilter() {
        return responseBodyFilter;
    }

    public GrpcPayloadFilter getRequestPayloadFilter() {
        return requestPayloadFilter;
    }

    public GrpcPayloadFilter getResponsePayloadFilter() {
        return responsePayloadFilter;
    }

    /**
     * Get the payload mapper.
     *
     * @return message to JSON mapper, or null for the mapper of the logging interceptor
     */

    public GrpcPayloadJsonMapper getPayloadJsonMapper() {
        return payloadJsonMapper;
    }
}
