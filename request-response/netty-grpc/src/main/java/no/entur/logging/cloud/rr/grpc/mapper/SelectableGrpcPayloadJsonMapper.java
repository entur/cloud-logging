package no.entur.logging.cloud.rr.grpc.mapper;

import com.google.protobuf.InvalidProtocolBufferException;
import com.google.protobuf.MessageOrBuilder;
import no.entur.logging.cloud.rr.grpc.filter.GrpcBodyFilter;
import no.entur.logging.cloud.rr.grpc.filter.GrpcPayloadConverter;
import no.entur.logging.cloud.rr.grpc.filter.GrpcPayloadFilter;

/**
 * Selects the mapper for the {@linkplain GrpcPayloadConverter} configured for the service or method.
 * Used directly, i.e. without selecting a converter, this is the {@linkplain GrpcPayloadConverter#JSON_FORMAT} mapper.
 */

public class SelectableGrpcPayloadJsonMapper implements GrpcPayloadJsonMapper {

    private final GrpcPayloadJsonMapper jsonFormatMapper;
    private final GrpcPayloadJsonMapper protobufToJsonMapper;

    /**
     * Constructor
     *
     * @param jsonFormatMapper     mapper for {@linkplain GrpcPayloadConverter#JSON_FORMAT}
     * @param protobufToJsonMapper mapper for {@linkplain GrpcPayloadConverter#PROTOBUF_TO_JSON}
     */

    public SelectableGrpcPayloadJsonMapper(GrpcPayloadJsonMapper jsonFormatMapper, GrpcPayloadJsonMapper protobufToJsonMapper) {
        this.jsonFormatMapper = jsonFormatMapper;
        this.protobufToJsonMapper = protobufToJsonMapper;
    }

    @Override
    public GrpcPayloadJsonMapper forConverter(GrpcPayloadConverter converter) {
        return switch (converter) {
            case JSON_FORMAT -> jsonFormatMapper;
            case PROTOBUF_TO_JSON -> protobufToJsonMapper;
        };
    }

    @Override
    public String map(MessageOrBuilder m, GrpcBodyFilter filter) throws InvalidProtocolBufferException {
        return jsonFormatMapper.map(m, filter);
    }

    @Override
    public String map(MessageOrBuilder m, GrpcPayloadFilter payloadFilter, GrpcBodyFilter bodyFilter) throws InvalidProtocolBufferException {
        return jsonFormatMapper.map(m, payloadFilter, bodyFilter);
    }

    @Override
    public boolean isDeferrable(MessageOrBuilder m) {
        return jsonFormatMapper.isDeferrable(m);
    }
}
