package no.entur.logging.cloud.rr.grpc.mapper;

import com.google.protobuf.MessageOrBuilder;
import no.entur.logging.cloud.rr.grpc.filter.GrpcPayloadFilter;
import no.entur.protobuf.json.AbstractProtobufJsonWriterBuilder;
import no.entur.protobuf.json.ProtobufJsonWriter;
import tools.jackson.core.JsonGenerator;

/**
 * Creates protobuf-to-json writers, one per payload filter.
 * <br><br>
 * The default is {@linkplain TranscodingProtobufJsonWriterFactory}. On Java 24+, the faster accessor writer can be used instead, i.e.
 *
 * <pre>
 * filter -&gt; ProtobufJsonWriterFactory.configure(AccessorProtobufJsonWriter.newBuilder().withTypeRegistry(typeRegistry).withMaxSize(maxSize), filter).build()
 * </pre>
 */

@FunctionalInterface
public interface ProtobufJsonWriterFactory {

    /**
     * Create a writer.
     *
     * @param filter payload filter
     * @return writer which applies the payload filter
     */

    ProtobufJsonWriter<MessageOrBuilder, JsonGenerator> create(GrpcPayloadFilter filter);

    /**
     * Apply a payload filter to a protobuf-to-json writer builder.
     *
     * @param builder writer builder
     * @param filter  payload filter
     * @param <B>     builder type
     * @return the builder
     */

    static <B extends AbstractProtobufJsonWriterBuilder<B>> B configure(B builder, GrpcPayloadFilter filter) {
        if (!filter.getAnonymizePaths().isEmpty()) {
            builder.withAnonymizePaths(filter.getAnonymizePaths());
        }
        if (!filter.getPrunePaths().isEmpty()) {
            builder.withPrunePaths(filter.getPrunePaths());
        }
        if (filter.getMaxStringLength() != -1) {
            builder.withMaxStringLength(filter.getMaxStringLength());
        }
        return builder;
    }

}
