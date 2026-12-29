package no.entur.logging.cloud.rr.grpc.mapper;

import com.google.protobuf.util.JsonFormat;
import no.entur.logging.cloud.rr.grpc.filter.GrpcBodyFilterCapability;
import no.entur.logging.cloud.rr.grpc.filter.GrpcBodyFilterDefinition;
import no.entur.logging.cloud.rr.grpc.filter.NoneGrpcBodyFilter;
import org.entur.oidc.grpc.test.GreetingRequest;
import org.junit.jupiter.api.Test;

import static com.google.common.truth.Truth.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class JsonFormatGrpcPayloadJsonConverterTest {

    private final JsonFormat.Printer printer = JsonPrinterFactory.createPrinter(false, TypeRegistryFactory.createDefaultTypeRegistry());

    private final GrpcPayloadJsonConverter converter = new JsonFormatGrpcPayloadJsonConverter(printer, 1024, 512);

    private final GreetingRequest request = GreetingRequest.newBuilder().setMessage("secret").setReturnMessageSize(5).build();
    private final GreetingRequest tooLarge = GreetingRequest.newBuilder().setMessage("a".repeat(1024)).build();

    @Test
    public void testConvert() throws Exception {
        assertThat(converter.convert(request)).isEqualTo(printer.print(request));
        assertThat(converter.convert(tooLarge)).isEqualTo("\"Omitted binary message size " + tooLarge.getSerializedSize() + "\"");
    }

    @Test
    public void testIsDeferrable() {
        assertThat(converter.isDeferrable(request)).isTrue();
        assertThat(converter.isDeferrable(tooLarge)).isFalse();
    }

    @Test
    public void testFilteringIsNotSupported() {
        for (GrpcBodyFilterCapability capability : GrpcBodyFilterCapability.values()) {
            assertThat(converter.supports(capability)).isFalse();
        }
        assertThrows(UnsupportedOperationException.class, () -> converter.withDefinition(GrpcBodyFilterDefinition.newBuilder().withAnonymizeKeys("message").build()));
    }

    @Test
    public void testMapper() throws Exception {
        GrpcPayloadJsonMapper mapper = new ConverterGrpcPayloadJsonMapper(converter);

        // the body filter is applied to the converted JSON
        assertThat(mapper.map(request, body -> body.replace("secret", "body filter"))).isEqualTo("{\"message\":\"body filter\",\"returnMessageSize\":\"5\"}");
        assertThat(mapper.map(GreetingRequest.getDefaultInstance(), NoneGrpcBodyFilter.getInstance())).isNull();
        assertThat(mapper.map(null, NoneGrpcBodyFilter.getInstance())).isNull();
        assertThat(mapper.isDeferrable(request)).isTrue();
        assertThat(mapper.isDeferrable(tooLarge)).isFalse();
    }
}
