package no.entur.logging.cloud.rr.grpc.filter;

import io.grpc.MethodDescriptor;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverter;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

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
		 * Set the converter for request and response bodies of all services, unless another converter is configured for the service or method.
		 * If no converter is configured, the converter of the logging interceptor is used, i.e. the {@linkplain GrpcPayloadJsonConverter} bean.
		 *
		 * @param converter converts messages to filtered JSON
		 * @return this builder
		 */

		public Builder defaultPayloadConverter(GrpcPayloadJsonConverter converter) {
			filters.setDefaultRequestPayloadConverter(converter);
			filters.setDefaultResponsePayloadConverter(converter);
			return this;
		}

		/**
		 * Set the converter for request and response bodies of a service, independently of the logging configured for the service.
		 *
		 * @param serviceName service name
		 * @param converter converts messages to filtered JSON
		 * @return this builder
		 */

		public Builder payloadConverterForService(String serviceName, GrpcPayloadJsonConverter converter) {
			return payloadConverterForService(serviceName, Collections.emptySet(), converter);
		}

		public Builder payloadConverterForService(String serviceName, String method, GrpcPayloadJsonConverter converter) {
			return payloadConverterForService(serviceName, Set.of(method), converter);
		}

		public Builder payloadConverterForService(String serviceName, MethodDescriptor<?, ?> method, GrpcPayloadJsonConverter converter) {
			return payloadConverterForService(serviceName, Set.of(method.getBareMethodName()), converter);
		}

		/**
		 * Set the converter for request and response bodies of a service or some of its methods. The most specific converter applies:
		 * method, service, then default.
		 *
		 * @param serviceName service name
		 * @param methods method names, or empty for the whole service
		 * @param converter converts messages to filtered JSON
		 * @return this builder
		 */

		public Builder payloadConverterForService(String serviceName, Set<String> methods, GrpcPayloadJsonConverter converter) {
			filters.putRequestPayloadConverter(serviceName, methods, converter);
			filters.putResponsePayloadConverter(serviceName, methods, converter);
			return this;
		}

		/**
		 * Set the converter for request bodies of all services, unless another converter is configured for the service or method.
		 * If no converter is configured, the converter of the logging interceptor is used, i.e. the {@linkplain GrpcPayloadJsonConverter} bean.
		 *
		 * @param converter converts messages to filtered JSON
		 * @return this builder
		 */

		public Builder defaultRequestPayloadConverter(GrpcPayloadJsonConverter converter) {
			filters.setDefaultRequestPayloadConverter(converter);
			return this;
		}

		/**
		 * Set the converter for request bodies of a service, independently of the logging configured for the service.
		 *
		 * @param serviceName service name
		 * @param converter converts messages to filtered JSON
		 * @return this builder
		 */

		public Builder requestPayloadConverterForService(String serviceName, GrpcPayloadJsonConverter converter) {
			return requestPayloadConverterForService(serviceName, Collections.emptySet(), converter);
		}

		public Builder requestPayloadConverterForService(String serviceName, String method, GrpcPayloadJsonConverter converter) {
			return requestPayloadConverterForService(serviceName, Set.of(method), converter);
		}

		public Builder requestPayloadConverterForService(String serviceName, MethodDescriptor<?, ?> method, GrpcPayloadJsonConverter converter) {
			return requestPayloadConverterForService(serviceName, Set.of(method.getBareMethodName()), converter);
		}

		/**
		 * Set the converter for request bodies of a service or some of its methods. The most specific converter applies:
		 * method, service, then default.
		 *
		 * @param serviceName service name
		 * @param methods method names, or empty for the whole service
		 * @param converter converts messages to filtered JSON
		 * @return this builder
		 */

		public Builder requestPayloadConverterForService(String serviceName, Set<String> methods, GrpcPayloadJsonConverter converter) {
			filters.putRequestPayloadConverter(serviceName, methods, converter);
			return this;
		}

		/**
		 * Set the converter for response bodies of all services, unless another converter is configured for the service or method.
		 * If no converter is configured, the converter of the logging interceptor is used, i.e. the {@linkplain GrpcPayloadJsonConverter} bean.
		 *
		 * @param converter converts messages to filtered JSON
		 * @return this builder
		 */

		public Builder defaultResponsePayloadConverter(GrpcPayloadJsonConverter converter) {
			filters.setDefaultResponsePayloadConverter(converter);
			return this;
		}

		/**
		 * Set the converter for response bodies of a service, independently of the logging configured for the service.
		 *
		 * @param serviceName service name
		 * @param converter converts messages to filtered JSON
		 * @return this builder
		 */

		public Builder responsePayloadConverterForService(String serviceName, GrpcPayloadJsonConverter converter) {
			return responsePayloadConverterForService(serviceName, Collections.emptySet(), converter);
		}

		public Builder responsePayloadConverterForService(String serviceName, String method, GrpcPayloadJsonConverter converter) {
			return responsePayloadConverterForService(serviceName, Set.of(method), converter);
		}

		public Builder responsePayloadConverterForService(String serviceName, MethodDescriptor<?, ?> method, GrpcPayloadJsonConverter converter) {
			return responsePayloadConverterForService(serviceName, Set.of(method.getBareMethodName()), converter);
		}

		/**
		 * Set the converter for response bodies of a service or some of its methods. The most specific converter applies:
		 * method, service, then default.
		 *
		 * @param serviceName service name
		 * @param methods method names, or empty for the whole service
		 * @param converter converts messages to filtered JSON
		 * @return this builder
		 */

		public Builder responsePayloadConverterForService(String serviceName, Set<String> methods, GrpcPayloadJsonConverter converter) {
			filters.putResponsePayloadConverter(serviceName, methods, converter);
			return this;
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
