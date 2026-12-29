package no.entur.logging.cloud.rr.grpc.filter;

import io.grpc.MethodDescriptor;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadFilterDefinition;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverter;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverterFactory;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverterProvider;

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
		 * Filter request and response bodies of all services, unless another filter is configured for the service or method.
		 *
		 * @param filter defines the filtering, i.e. {@code filter -> filter.withAnonymizeKeys("password")}
		 * @return this builder
		 */

		public Builder defaultPayloadFilter(Consumer<GrpcPayloadFilterDefinition.Builder> filter) {
			GrpcPayloadFilterDefinition definition = toDefinition(filter);
			filters.setDefaultRequestPayloadFilter(definition);
			filters.setDefaultResponsePayloadFilter(definition);
			return this;
		}

		public Builder payloadFilterForService(String serviceName, Consumer<GrpcPayloadFilterDefinition.Builder> filter) {
			return payloadFilterForService(serviceName, Collections.emptySet(), filter);
		}

		public Builder payloadFilterForService(String serviceName, String method, Consumer<GrpcPayloadFilterDefinition.Builder> filter) {
			return payloadFilterForService(serviceName, Set.of(method), filter);
		}

		public Builder payloadFilterForService(String serviceName, MethodDescriptor<?, ?> method, Consumer<GrpcPayloadFilterDefinition.Builder> filter) {
			return payloadFilterForService(serviceName, Set.of(method.getBareMethodName()), filter);
		}

		/**
		 * Filter request and response bodies of a service or some of its methods, independently of the logging configured for them.
		 * Performed by the configured {@linkplain GrpcPayloadJsonConverterFactory}, otherwise by the first available
		 * {@linkplain GrpcPayloadJsonConverterProvider} which supports it.
		 * <br><br>
		 * The most specific filter applies (filters are not combined): method, service, then default. An empty filter turns filtering off.
		 *
		 * @param serviceName service name
		 * @param methods method names, or empty for the whole service
		 * @param filter defines the filtering, i.e. {@code filter -> filter.withAnonymizeKeys("password")}
		 * @return this builder
		 */

		public Builder payloadFilterForService(String serviceName, Set<String> methods, Consumer<GrpcPayloadFilterDefinition.Builder> filter) {
			GrpcPayloadFilterDefinition definition = toDefinition(filter);
			filters.putRequestPayloadFilter(serviceName, methods, definition);
			filters.putResponsePayloadFilter(serviceName, methods, definition);
			return this;
		}

		/**
		 * Filter request bodies of all services, unless another filter is configured for the service or method.
		 *
		 * @param filter defines the filtering, i.e. {@code filter -> filter.withAnonymizeKeys("password")}
		 * @return this builder
		 */

		public Builder defaultRequestPayloadFilter(Consumer<GrpcPayloadFilterDefinition.Builder> filter) {
			GrpcPayloadFilterDefinition definition = toDefinition(filter);
			filters.setDefaultRequestPayloadFilter(definition);
			return this;
		}

		public Builder requestPayloadFilterForService(String serviceName, Consumer<GrpcPayloadFilterDefinition.Builder> filter) {
			return requestPayloadFilterForService(serviceName, Collections.emptySet(), filter);
		}

		public Builder requestPayloadFilterForService(String serviceName, String method, Consumer<GrpcPayloadFilterDefinition.Builder> filter) {
			return requestPayloadFilterForService(serviceName, Set.of(method), filter);
		}

		public Builder requestPayloadFilterForService(String serviceName, MethodDescriptor<?, ?> method, Consumer<GrpcPayloadFilterDefinition.Builder> filter) {
			return requestPayloadFilterForService(serviceName, Set.of(method.getBareMethodName()), filter);
		}

		/**
		 * Filter request bodies of a service or some of its methods, independently of the logging configured for them.
		 * Performed by the configured {@linkplain GrpcPayloadJsonConverterFactory}, otherwise by the first available
		 * {@linkplain GrpcPayloadJsonConverterProvider} which supports it.
		 * <br><br>
		 * The most specific filter applies (filters are not combined): method, service, then default. An empty filter turns filtering off.
		 *
		 * @param serviceName service name
		 * @param methods method names, or empty for the whole service
		 * @param filter defines the filtering, i.e. {@code filter -> filter.withAnonymizeKeys("password")}
		 * @return this builder
		 */

		public Builder requestPayloadFilterForService(String serviceName, Set<String> methods, Consumer<GrpcPayloadFilterDefinition.Builder> filter) {
			GrpcPayloadFilterDefinition definition = toDefinition(filter);
			filters.putRequestPayloadFilter(serviceName, methods, definition);
			return this;
		}

		/**
		 * Filter response bodies of all services, unless another filter is configured for the service or method.
		 *
		 * @param filter defines the filtering, i.e. {@code filter -> filter.withAnonymizeKeys("password")}
		 * @return this builder
		 */

		public Builder defaultResponsePayloadFilter(Consumer<GrpcPayloadFilterDefinition.Builder> filter) {
			GrpcPayloadFilterDefinition definition = toDefinition(filter);
			filters.setDefaultResponsePayloadFilter(definition);
			return this;
		}

		public Builder responsePayloadFilterForService(String serviceName, Consumer<GrpcPayloadFilterDefinition.Builder> filter) {
			return responsePayloadFilterForService(serviceName, Collections.emptySet(), filter);
		}

		public Builder responsePayloadFilterForService(String serviceName, String method, Consumer<GrpcPayloadFilterDefinition.Builder> filter) {
			return responsePayloadFilterForService(serviceName, Set.of(method), filter);
		}

		public Builder responsePayloadFilterForService(String serviceName, MethodDescriptor<?, ?> method, Consumer<GrpcPayloadFilterDefinition.Builder> filter) {
			return responsePayloadFilterForService(serviceName, Set.of(method.getBareMethodName()), filter);
		}

		/**
		 * Filter response bodies of a service or some of its methods, independently of the logging configured for them.
		 * Performed by the configured {@linkplain GrpcPayloadJsonConverterFactory}, otherwise by the first available
		 * {@linkplain GrpcPayloadJsonConverterProvider} which supports it.
		 * <br><br>
		 * The most specific filter applies (filters are not combined): method, service, then default. An empty filter turns filtering off.
		 *
		 * @param serviceName service name
		 * @param methods method names, or empty for the whole service
		 * @param filter defines the filtering, i.e. {@code filter -> filter.withAnonymizeKeys("password")}
		 * @return this builder
		 */

		public Builder responsePayloadFilterForService(String serviceName, Set<String> methods, Consumer<GrpcPayloadFilterDefinition.Builder> filter) {
			GrpcPayloadFilterDefinition definition = toDefinition(filter);
			filters.putResponsePayloadFilter(serviceName, methods, definition);
			return this;
		}

		/**
		 * Set the max size of bodies converted by a {@linkplain GrpcPayloadJsonConverterFactory} or {@linkplain GrpcPayloadJsonConverterProvider}.
		 * Larger bodies are omitted, i.e. replaced with a short description. Filters can define a smaller size, see
		 * {@linkplain GrpcPayloadFilterDefinition.Builder#withMaxBodySize(int)}. The converter of the logging interceptor has its own limit.
		 *
		 * @param maxBodySize max length of the (filtered) JSON, 200 KiB by default
		 * @return this builder
		 */

		public Builder maxBodySize(int maxBodySize) {
			filters.setMaxBodySize(maxBodySize);
			return this;
		}

		/**
		 * Set the factory which creates request and response payload converters for all services, unless another factory is configured for the service or method.
		 * Without a factory, bodies without a filter are converted by the converter of the logging interceptor, i.e. the
		 * {@linkplain GrpcPayloadJsonConverter} bean, and other bodies using the available {@linkplain GrpcPayloadJsonConverterProvider}s.
		 *
		 * @param factory creates a converter from a filter definition
		 * @return this builder
		 */

		public Builder defaultPayloadConverterFactory(GrpcPayloadJsonConverterFactory factory) {
			filters.setDefaultRequestPayloadConverterFactory(factory);
			filters.setDefaultResponsePayloadConverterFactory(factory);
			return this;
		}

		public Builder payloadConverterFactoryForService(String serviceName, GrpcPayloadJsonConverterFactory factory) {
			return payloadConverterFactoryForService(serviceName, Collections.emptySet(), factory);
		}

		public Builder payloadConverterFactoryForService(String serviceName, String method, GrpcPayloadJsonConverterFactory factory) {
			return payloadConverterFactoryForService(serviceName, Set.of(method), factory);
		}

		public Builder payloadConverterFactoryForService(String serviceName, MethodDescriptor<?, ?> method, GrpcPayloadJsonConverterFactory factory) {
			return payloadConverterFactoryForService(serviceName, Set.of(method.getBareMethodName()), factory);
		}

		/**
		 * Set the factory which creates request and response payload converters for a service or some of its methods, independently of the logging and filters
		 * configured for them. Also used if no filter is configured. The most specific factory applies: method, service, then default.
		 *
		 * @param serviceName service name
		 * @param methods method names, or empty for the whole service
		 * @param factory creates a converter from a filter definition
		 * @return this builder
		 */

		public Builder payloadConverterFactoryForService(String serviceName, Set<String> methods, GrpcPayloadJsonConverterFactory factory) {
			filters.putRequestPayloadConverterFactory(serviceName, methods, factory);
			filters.putResponsePayloadConverterFactory(serviceName, methods, factory);
			return this;
		}

		/**
		 * Set the factory which creates request payload converters for all services, unless another factory is configured for the service or method.
		 * See {@linkplain #defaultPayloadConverterFactory(GrpcPayloadJsonConverterFactory)}.
		 *
		 * @param factory creates a converter from a filter definition
		 * @return this builder
		 */

		public Builder defaultRequestPayloadConverterFactory(GrpcPayloadJsonConverterFactory factory) {
			filters.setDefaultRequestPayloadConverterFactory(factory);
			return this;
		}

		public Builder requestPayloadConverterFactoryForService(String serviceName, GrpcPayloadJsonConverterFactory factory) {
			return requestPayloadConverterFactoryForService(serviceName, Collections.emptySet(), factory);
		}

		public Builder requestPayloadConverterFactoryForService(String serviceName, String method, GrpcPayloadJsonConverterFactory factory) {
			return requestPayloadConverterFactoryForService(serviceName, Set.of(method), factory);
		}

		public Builder requestPayloadConverterFactoryForService(String serviceName, MethodDescriptor<?, ?> method, GrpcPayloadJsonConverterFactory factory) {
			return requestPayloadConverterFactoryForService(serviceName, Set.of(method.getBareMethodName()), factory);
		}

		/**
		 * Set the factory which creates request payload converters for a service or some of its methods, independently of the logging and filters
		 * configured for them. Also used if no filter is configured. The most specific factory applies: method, service, then default.
		 *
		 * @param serviceName service name
		 * @param methods method names, or empty for the whole service
		 * @param factory creates a converter from a filter definition
		 * @return this builder
		 */

		public Builder requestPayloadConverterFactoryForService(String serviceName, Set<String> methods, GrpcPayloadJsonConverterFactory factory) {
			filters.putRequestPayloadConverterFactory(serviceName, methods, factory);
			return this;
		}

		/**
		 * Set the factory which creates response payload converters for all services, unless another factory is configured for the service or method.
		 * See {@linkplain #defaultPayloadConverterFactory(GrpcPayloadJsonConverterFactory)}.
		 *
		 * @param factory creates a converter from a filter definition
		 * @return this builder
		 */

		public Builder defaultResponsePayloadConverterFactory(GrpcPayloadJsonConverterFactory factory) {
			filters.setDefaultResponsePayloadConverterFactory(factory);
			return this;
		}

		public Builder responsePayloadConverterFactoryForService(String serviceName, GrpcPayloadJsonConverterFactory factory) {
			return responsePayloadConverterFactoryForService(serviceName, Collections.emptySet(), factory);
		}

		public Builder responsePayloadConverterFactoryForService(String serviceName, String method, GrpcPayloadJsonConverterFactory factory) {
			return responsePayloadConverterFactoryForService(serviceName, Set.of(method), factory);
		}

		public Builder responsePayloadConverterFactoryForService(String serviceName, MethodDescriptor<?, ?> method, GrpcPayloadJsonConverterFactory factory) {
			return responsePayloadConverterFactoryForService(serviceName, Set.of(method.getBareMethodName()), factory);
		}

		/**
		 * Set the factory which creates response payload converters for a service or some of its methods, independently of the logging and filters
		 * configured for them. Also used if no filter is configured. The most specific factory applies: method, service, then default.
		 *
		 * @param serviceName service name
		 * @param methods method names, or empty for the whole service
		 * @param factory creates a converter from a filter definition
		 * @return this builder
		 */

		public Builder responsePayloadConverterFactoryForService(String serviceName, Set<String> methods, GrpcPayloadJsonConverterFactory factory) {
			filters.putResponsePayloadConverterFactory(serviceName, methods, factory);
			return this;
		}

		private static GrpcPayloadFilterDefinition toDefinition(Consumer<GrpcPayloadFilterDefinition.Builder> filter) {
			GrpcPayloadFilterDefinition.Builder builder = GrpcPayloadFilterDefinition.newBuilder();
			filter.accept(builder);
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
		 * @throws IllegalStateException if filtering is defined for logged bodies, but not supported by any available implementation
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
