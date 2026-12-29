package no.entur.logging.cloud.rr.grpc.mapper;

import com.google.protobuf.util.JsonFormat;
import no.entur.logging.cloud.rr.grpc.filter.GrpcPayloadFilter;
import no.entur.logging.cloud.rr.grpc.filter.NoneGrpcBodyFilter;
import org.entur.oidc.grpc.test.GreetingRequest;
import org.entur.oidc.grpc.test.GreetingResponse;
import org.junit.jupiter.api.Test;

import static com.google.common.truth.Truth.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class ProtobufJsonWriterGrpcPayloadJsonConverterTest {

    private final ProtobufJsonWriterGrpcPayloadJsonConverter converter = new ProtobufJsonWriterGrpcPayloadJsonConverter(new TranscodingProtobufJsonWriterFactory(TypeRegistryFactory.createDefaultTypeRegistry(), 1024), 512);

    private final GreetingRequest request = GreetingRequest.newBuilder().setMessage("secret").setReturnMessageSize(5).build();

    @Test
    public void testSameAsJsonFormat() throws Exception {
        String expected = JsonFormat.printer().omittingInsignificantWhitespace().print(request);

        assertThat(converter.convert(request)).isEqualTo(expected);
        assertThat(converter.convert(request)).isEqualTo(expected);
        assertThat(converter.convert(request.toBuilder())).isEqualTo(expected);
    }

    @Test
    public void testAnonymize() throws Exception {
        GrpcPayloadFilter filter = GrpcPayloadFilter.newBuilder().withAnonymizeKeys("message").build();

        assertThat(converter.withFilter(filter).convert(request)).isEqualTo("{\"message\":\"*\",\"returnMessageSize\":\"5\"}");
    }

    @Test
    public void testPrune() throws Exception {
        GrpcPayloadFilter filter = GrpcPayloadFilter.newBuilder().withPrunePaths("$.message").build();

        assertThat(converter.withFilter(filter).convert(request)).isEqualTo("{\"message\":\"[removed]\",\"returnMessageSize\":\"5\"}");
    }

    @Test
    public void testMaxStringLength() throws Exception {
        GrpcPayloadFilter filter = GrpcPayloadFilter.newBuilder().withMaxStringLength(3).build();

        GreetingRequest request = GreetingRequest.newBuilder().setMessage("abcdefghijklmnopqrstuvwxyz").build();

        assertThat(converter.withFilter(filter).convert(request)).isEqualTo("{\"message\":\"abc... + 23\"}");
    }

    @Test
    public void testMaxSizeTruncatesToValidJson() throws Exception {
        GreetingResponse response = GreetingResponse.newBuilder().setStatus(5).setMessage("a".repeat(2048)).build();

        String json = converter.convert(response);

        assertThat(json).isEqualTo("{\"status\":\"5\"}");
    }

    @Test
    public void testMaxSizeOmitsMessageIfFirstFieldDoesNotFit() throws Exception {
        GreetingRequest request = GreetingRequest.newBuilder().setMessage("a".repeat(2048)).setReturnMessageSize(5).build();

        assertThat(converter.convert(request)).isEqualTo("\"Omitted binary message size " + request.getSerializedSize() + "\"");
        assertThat(converter.convert(request.toBuilder())).isEqualTo("\"Omitted message\"");
    }

    @Test
    public void testEmpty() throws Exception {
        GrpcPayloadJsonMapper mapper = new ConverterGrpcPayloadJsonMapper(converter);

        assertThat(mapper.map(GreetingRequest.getDefaultInstance(), NoneGrpcBodyFilter.getInstance())).isNull();
        assertThat(mapper.map(null, NoneGrpcBodyFilter.getInstance())).isNull();
    }

    @Test
    public void testIsDeferrable() {
        assertThat(converter.isDeferrable(request)).isTrue();
        assertThat(converter.isDeferrable(GreetingRequest.newBuilder().setMessage("a".repeat(512)).build())).isFalse();
        // unknown size
        assertThat(converter.isDeferrable(request.toBuilder())).isFalse();
    }

    @Test
    public void testBodyFilterIsAppliedToConvertedJson() throws Exception {
        GrpcPayloadJsonMapper mapper = new ConverterGrpcPayloadJsonMapper(converter);

        assertThat(mapper.map(request, body -> body.replace("secret", "body filter"))).isEqualTo("{\"message\":\"body filter\",\"returnMessageSize\":\"5\"}");
        assertThat(mapper.isDeferrable(request)).isTrue();
    }

    @Test
    public void testFilteringSupport() throws Exception {
        assertThat(converter.isFilteringSupported()).isTrue();

        GrpcPayloadJsonConverter jsonFormat = new JsonFormatGrpcPayloadJsonConverter(JsonPrinterFactory.createPrinter(false, TypeRegistryFactory.createDefaultTypeRegistry()), 1024, 512);
        assertThat(jsonFormat.isFilteringSupported()).isFalse();
        assertThrows(UnsupportedOperationException.class, () -> jsonFormat.withFilter(GrpcPayloadFilter.newBuilder().withAnonymizeKeys("message").build()));

        assertThat(jsonFormat.convert(request)).isEqualTo(converter.convert(request));
        assertThat(jsonFormat.isDeferrable(request)).isTrue();
    }
}
