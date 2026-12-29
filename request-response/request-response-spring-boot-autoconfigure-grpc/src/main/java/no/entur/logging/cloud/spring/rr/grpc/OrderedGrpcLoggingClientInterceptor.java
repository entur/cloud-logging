package no.entur.logging.cloud.spring.rr.grpc;

import no.entur.logging.cloud.rr.grpc.GrpcLoggingClientInterceptor;
import no.entur.logging.cloud.rr.grpc.GrpcSink;
import no.entur.logging.cloud.rr.grpc.filter.GrpcClientLoggingFilters;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcMetadataJsonMapper;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverter;
import org.springframework.core.Ordered;

public class OrderedGrpcLoggingClientInterceptor extends GrpcLoggingClientInterceptor implements Ordered {

    protected final int order;
    public OrderedGrpcLoggingClientInterceptor(GrpcSink sink, GrpcClientLoggingFilters filters, GrpcMetadataJsonMapper metadataJsonMapper, GrpcPayloadJsonConverter payloadConverter, int order) {
        this(sink, filters, metadataJsonMapper, payloadConverter, false, false, -1, order);
    }

    public OrderedGrpcLoggingClientInterceptor(GrpcSink sink, GrpcClientLoggingFilters filters, GrpcMetadataJsonMapper metadataJsonMapper, GrpcPayloadJsonConverter payloadConverter, boolean deferredBodyMapping, boolean deferBodyMappingToEncoder, int maxBodySize, int order) {
        super(sink, filters, metadataJsonMapper, payloadConverter, deferredBodyMapping, deferBodyMappingToEncoder, maxBodySize);
        this.order = order;
    }

    @Override
    public int getOrder() {
        return order;
    }
}
