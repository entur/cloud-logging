package no.entur.logging.cloud.rr.grpc.filter;

import io.grpc.MethodDescriptor;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverter;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverterFactory;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

public class GrpcServerLoggingFilters {

	public static Builder newBuilder() {
		return new Builder();
	}

	public static GrpcServerLoggingFilters full() {
		return new GrpcServerLoggingFilters.Builder().fullDefaultLogging().build();
	}

	public static GrpcServerLoggingFilters classic() {
		return new GrpcServerLoggingFilters.Builder().classicDefaultLogging().build();
	}

	public static class Builder {

		private final GrpcServiceMethodLogFilters filters = new GrpcServiceMethodLogFilters();

		public Builder defaultFilter(GrpcLogFilter filter) {
			filters.setDefaultLogFilter(filter);
			return this;
		}

		/**
		 * Set the payload converter for all services, unless another converter is configured for the service or method.
		 * If no converter is configured, the converter of the logging interceptor is used, i.e. the {@linkplain GrpcPayloadJsonConverter} bean.
		 *
		 * @param converter payload converter factory, i.e. {@code definition -> converter} for a converter which does not filter
		 * @return this builder
		 */

		public Builder defaultPayloadConverter(GrpcPayloadJsonConverterFactory converter) {
			filters.setDefaultPayloadConverter(converter);
			return this;
		}

		/**
		 * Set the payload converter for a service, independently of the logging configured for the service.
		 *
		 * @param serviceName service name
		 * @param converter payload converter factory, i.e. {@code definition -> converter} for a converter which does not filter
		 * @return this builder
		 */

		public Builder payloadConverterForService(String serviceName, GrpcPayloadJsonConverterFactory converter) {
			return payloadConverterForService(serviceName, Collections.emptySet(), converter);
		}

		public Builder payloadConverterForService(String serviceName, String method, GrpcPayloadJsonConverterFactory converter) {
			return payloadConverterForService(serviceName, Set.of(method), converter);
		}

		public Builder payloadConverterForService(String serviceName, MethodDescriptor<?, ?> method, GrpcPayloadJsonConverterFactory converter) {
			return payloadConverterForService(serviceName, Set.of(method.getBareMethodName()), converter);
		}

		/**
		 * Set the payload converter for a service or some of its methods. The most specific converter applies:
		 * method, service, then default.
		 *
		 * @param serviceName service name
		 * @param methods method names, or empty for the whole service
		 * @param converter payload converter factory, i.e. {@code definition -> converter} for a converter which does not filter
		 * @return this builder
		 */

		public Builder payloadConverterForService(String serviceName, Set<String> methods, GrpcPayloadJsonConverterFactory converter) {
			filters.putPayloadConverter(serviceName, methods, converter);
			return this;
		}

		/**
		 * Set the filter for request and response bodies of all services, unless another filter is configured for the service or method.
		 * Applied to the converted JSON. Which filtering to perform can be defined using i.e. {@linkplain #defaultRequestBodyFilter(Consumer)}.
		 *
		 * @param filter body filter factory
		 * @return this builder
		 */

		public Builder defaultBodyFilter(GrpcBodyFilterFactory filter) {
			return defaultBodyFilter(filter, filter);
		}

		/**
		 * Set the filters for request and response bodies of all services, unless other filters are configured for the service or method.
		 *
		 * @param requestFilter request body filter factory, or null for none
		 * @param responseFilter response body filter factory, or null for none
		 * @return this builder
		 */

		public Builder defaultBodyFilter(GrpcBodyFilterFactory requestFilter, GrpcBodyFilterFactory responseFilter) {
			filters.setDefaultBodyFilters(requestFilter, responseFilter);
			return this;
		}

		/**
		 * Set the filter for request and response bodies of a service, independently of the logging configured for the service.
		 *
		 * @param serviceName service name
		 * @param filter body filter factory
		 * @return this builder
		 */

		public Builder bodyFilterForService(String serviceName, GrpcBodyFilterFactory filter) {
			return bodyFilterForService(serviceName, Collections.emptySet(), filter, filter);
		}

		public Builder bodyFilterForService(String serviceName, String method, GrpcBodyFilterFactory filter) {
			return bodyFilterForService(serviceName, Set.of(method), filter, filter);
		}

		public Builder bodyFilterForService(String serviceName, MethodDescriptor<?, ?> method, GrpcBodyFilterFactory filter) {
			return bodyFilterForService(serviceName, Set.of(method.getBareMethodName()), filter, filter);
		}

		/**
		 * Set the filters for request and/or response bodies of a service or some of its methods. The most specific filter applies:
		 * method, service, then default.
		 *
		 * @param serviceName service name
		 * @param methods method names, or empty for the whole service
		 * @param requestFilter request body filter factory, or null to fall back to the service (or default) request body filter
		 * @param responseFilter response body filter factory, or null to fall back to the service (or default) response body filter
		 * @return this builder
		 */

		public Builder bodyFilterForService(String serviceName, Set<String> methods, GrpcBodyFilterFactory requestFilter, GrpcBodyFilterFactory responseFilter) {
			filters.putBodyFilters(serviceName, methods, requestFilter, responseFilter);
			return this;
		}

		/**
		 * Filter request bodies of all services, unless another request body filter is configured for the service or method.
		 * Performed by the configured payload converter or {@linkplain GrpcBodyFilter}, see {@linkplain GrpcBodyFilter#performs(GrpcBodyFilterCapability)}.
		 *
		 * @param filter defines the filter, i.e. {@code filter -> filter.withAnonymizeKeys("password")}
		 * @return this builder
		 */

		public Builder defaultRequestBodyFilter(Consumer<GrpcBodyFilterDefinition.Builder> filter) {
			filters.setDefaultRequestDefinition(toDefinition(filter));
			return this;
		}

		/**
		 * Filter request bodies of a service, independently of the logging configured for the service.
		 *
		 * @param serviceName service name
		 * @param filter defines the filter, i.e. {@code filter -> filter.withAnonymizeKeys("password")}
		 * @return this builder
		 */

		public Builder requestBodyFilterForService(String serviceName, Consumer<GrpcBodyFilterDefinition.Builder> filter) {
			return requestBodyFilterForService(serviceName, Collections.emptySet(), filter);
		}

		public Builder requestBodyFilterForService(String serviceName, String method, Consumer<GrpcBodyFilterDefinition.Builder> filter) {
			return requestBodyFilterForService(serviceName, Set.of(method), filter);
		}

		public Builder requestBodyFilterForService(String serviceName, MethodDescriptor<?, ?> method, Consumer<GrpcBodyFilterDefinition.Builder> filter) {
			return requestBodyFilterForService(serviceName, Set.of(method.getBareMethodName()), filter);
		}

		/**
		 * Filter request bodies of a service or some of its methods, independently of the logging configured for the service or methods.
		 * The most specific filter applies (filters are not combined): method, service, then default. An empty definition turns filtering off.
		 *
		 * @param serviceName service name
		 * @param methods method names, or empty for the whole service
		 * @param filter defines the filter
		 * @return this builder
		 */

		public Builder requestBodyFilterForService(String serviceName, Set<String> methods, Consumer<GrpcBodyFilterDefinition.Builder> filter) {
			filters.putRequestDefinition(serviceName, methods, toDefinition(filter));
			return this;
		}

		/**
		 * Filter response bodies of all services, unless another response body filter is configured for the service or method.
		 * Performed by the configured payload converter or {@linkplain GrpcBodyFilter}, see {@linkplain GrpcBodyFilter#performs(GrpcBodyFilterCapability)}.
		 *
		 * @param filter defines the filter, i.e. {@code filter -> filter.withAnonymizeKeys("password")}
		 * @return this builder
		 */

		public Builder defaultResponseBodyFilter(Consumer<GrpcBodyFilterDefinition.Builder> filter) {
			filters.setDefaultResponseDefinition(toDefinition(filter));
			return this;
		}

		/**
		 * Filter response bodies of a service, independently of the logging configured for the service.
		 *
		 * @param serviceName service name
		 * @param filter defines the filter, i.e. {@code filter -> filter.withAnonymizeKeys("password")}
		 * @return this builder
		 */

		public Builder responseBodyFilterForService(String serviceName, Consumer<GrpcBodyFilterDefinition.Builder> filter) {
			return responseBodyFilterForService(serviceName, Collections.emptySet(), filter);
		}

		public Builder responseBodyFilterForService(String serviceName, String method, Consumer<GrpcBodyFilterDefinition.Builder> filter) {
			return responseBodyFilterForService(serviceName, Set.of(method), filter);
		}

		public Builder responseBodyFilterForService(String serviceName, MethodDescriptor<?, ?> method, Consumer<GrpcBodyFilterDefinition.Builder> filter) {
			return responseBodyFilterForService(serviceName, Set.of(method.getBareMethodName()), filter);
		}

		/**
		 * Filter response bodies of a service or some of its methods, independently of the logging configured for the service or methods.
		 * The most specific filter applies (filters are not combined): method, service, then default. An empty definition turns filtering off.
		 *
		 * @param serviceName service name
		 * @param methods method names, or empty for the whole service
		 * @param filter defines the filter
		 * @return this builder
		 */

		public Builder responseBodyFilterForService(String serviceName, Set<String> methods, Consumer<GrpcBodyFilterDefinition.Builder> filter) {
			filters.putResponseDefinition(serviceName, methods, toDefinition(filter));
			return this;
		}

		private static GrpcBodyFilterDefinition toDefinition(Consumer<GrpcBodyFilterDefinition.Builder> consumer) {
			GrpcBodyFilterDefinition.Builder builder = GrpcBodyFilterDefinition.newBuilder();
			consumer.accept(builder);
			return builder.build();
		}

		public Builder requestSummaryLoggingForService(String serviceName) {
			return loggingForService(serviceName, GrpcLogFilter.REQUEST_SUMMARY);
		}

		public Builder requestSummaryLoggingForService(String serviceName, String ... methods) {
			return loggingForService(serviceName, toSet(methods), GrpcLogFilter.REQUEST_SUMMARY);
		}

		public Builder fullLoggingForService(String serviceName) {
			return loggingForService(serviceName, GrpcLogFilter.FULL);
		}

		public Builder fullLoggingForService(String serviceName, String ... methods) {
			return loggingForService(serviceName, toSet(methods), GrpcLogFilter.FULL);
		}

		public Builder classicLoggingForService(String serviceName, String ... methods) {
			return loggingForService(serviceName, toSet(methods), GrpcLogFilter.REQUEST_RESPONSE);
		}

		public Builder classicLoggingForService(String serviceName) {
			return loggingForService(serviceName, GrpcLogFilter.REQUEST_RESPONSE);
		}

		public Builder summaryLoggingForService(String serviceName, String ... methods) {
			return loggingForService(serviceName, toSet(methods), GrpcLogFilter.SUMMARY);
		}

		public Builder summaryLoggingForService(String serviceName) {
			return loggingForService(serviceName, GrpcLogFilter.SUMMARY);
		}

		public Builder noLoggingForService(String serviceName, String ... methods) {
			return loggingForService(serviceName, toSet(methods), GrpcLogFilter.NONE);
		}


		public Builder noLoggingForService(String serviceName) {
			return loggingForService(serviceName, GrpcLogFilter.NONE);
		}

		public Builder requestSummaryLoggingForService(String serviceName, MethodDescriptor ... methods) {
			return loggingForService(serviceName, toSet(methods), GrpcLogFilter.REQUEST_SUMMARY);
		}

		public Builder fullLoggingForService(String serviceName, MethodDescriptor ... methods) {
			return loggingForService(serviceName, toSet(methods), GrpcLogFilter.FULL);
		}

		public Builder classicLoggingForService(String serviceName, MethodDescriptor ... methods) {
			return loggingForService(serviceName, toSet(methods), GrpcLogFilter.REQUEST_RESPONSE);
		}

		public Builder summaryLoggingForService(String serviceName, MethodDescriptor... methods) {
			return loggingForService(serviceName, toSet(methods), GrpcLogFilter.SUMMARY);
		}

		public Builder noLoggingForService(String serviceName, MethodDescriptor ... methods) {
			return loggingForService(serviceName, toSet(methods), GrpcLogFilter.NONE);
		}

		public Builder loggingForService(String serviceName, Set<String> methods, GrpcLogFilter filter) {
			filters.putLogFilter(serviceName, methods, filter);
			return this;
		}

		public Builder loggingForService(String serviceName, MethodDescriptor<?, ?> method, GrpcLogFilter filter) {
			return loggingForService(serviceName, Set.of(method.getBareMethodName()), filter);
		}

		public Builder loggingForService(String serviceName, GrpcLogFilter filter) {
			return loggingForService(serviceName, Collections.emptySet(), filter);
		}

		public Builder loggingForService(String serviceName, String method, GrpcLogFilter filter) {
			return loggingForService(serviceName, Set.of(method), filter);
		}

		public Builder noDefaultLogging() {
			return defaultFilter(GrpcLogFilter.NONE);
		}

		public Builder summaryDefaultLogging() {
			return defaultFilter(GrpcLogFilter.SUMMARY);
		}

		public Builder classicDefaultLogging() {
			return defaultFilter(GrpcLogFilter.REQUEST_RESPONSE);
		}

		public Builder fullDefaultLogging() {
			return defaultFilter(GrpcLogFilter.FULL);
		}

		public Builder requestSummaryDefaultLogging() {
			return defaultFilter(GrpcLogFilter.REQUEST_SUMMARY);
		}

		private static Set<String> toSet(String[] methods) {
			Set<String> objects = new HashSet<>(methods.length * 2);
			for (String method : methods) {
				objects.add(method);
			}
			return objects;
		}

		private static Set<String> toSet(MethodDescriptor[] methods) {
			Set<String> objects = new HashSet<>(methods.length * 2);
			for (MethodDescriptor method : methods) {
				objects.add(method.getBareMethodName());
			}
			return objects;
		}

		/**
		 * Build the filters.
		 *
		 * @return filters
		 * @throws IllegalStateException if filtering is defined for logged bodies, but not performed by the payload converter or body filter
		 */

		public GrpcServerLoggingFilters build() {
			if(filters.getDefaultLogFilter() == null) {
				throw new IllegalStateException("Expected default behaviour");
			}

			Map<String, ServiceFilter> results = new HashMap<>();

			for (Map.Entry<String, Set<String>> entry : filters.getNames().entrySet()) {
				String serviceName = entry.getKey();

				Map<String, GrpcLogFilter> methodFilters = new HashMap<>();
				for (String methodName : entry.getValue()) {
					methodFilters.put(methodName, filters.resolve(serviceName, methodName));
				}

				ServiceFilter serviceFilter = new ServiceFilter();
				serviceFilter.setServiceFilter(filters.resolve(serviceName, null));
				serviceFilter.setMethodFilters(methodFilters);
				results.put(serviceName, serviceFilter);
			}

			return new GrpcServerLoggingFilters(results, filters.resolve(null, null));
		}
	}

	private static class ServiceFilter {

		private GrpcLogFilter serviceFilter;

		private Map<String, GrpcLogFilter> methodFilters = Collections.emptyMap();

		public void setServiceFilter(GrpcLogFilter serviceFilter) {
			this.serviceFilter = serviceFilter;
		}

		public void setMethodFilters(Map<String, GrpcLogFilter> methodFilters) {
			this.methodFilters = methodFilters;
		}

		public GrpcLogFilter getFilter(String method) {
			GrpcLogFilter methodFilter = methodFilters.get(method);
			if(methodFilter != null) {
				return methodFilter;
			}
			return serviceFilter;
		}
	}


	protected final Map<String, ServiceFilter> serviceFilters;
	protected final GrpcLogFilter defaultFilter;

	protected GrpcServerLoggingFilters(Map<String, ServiceFilter> serviceFilters, GrpcLogFilter defaultFilter) {
		this.serviceFilters = serviceFilters;
		this.defaultFilter = defaultFilter;
	}


	public GrpcLogFilter getFilter(String serviceName, String serviceMethod) {

		ServiceFilter serviceFilter = serviceFilters.get(serviceName);
		if(serviceFilter == null) {
			return defaultFilter;
		}

		GrpcLogFilter filter = serviceFilter.getFilter(serviceMethod);
		if(filter != null) {
			return filter;
		}

		return defaultFilter;
	}

}
