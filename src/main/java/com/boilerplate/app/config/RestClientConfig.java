package com.boilerplate.app.config;

import com.boilerplate.app.common.constant.HeaderConstants;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Configuration
public class RestClientConfig {

    @Bean
    public RestClient externalApiRestClient(
            RestClient.Builder builder,
            @Value("${app.external-api.base-url}") String baseUrl,
            @Value("${app.external-api.connect-timeout-ms:3000}") int connectTimeoutMs,
            @Value("${app.external-api.read-timeout-ms:5000}") int readTimeoutMs
    ) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        requestFactory.setReadTimeout(Duration.ofMillis(readTimeoutMs));

        return builder
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .requestInterceptor((request, body, execution) -> {
                    String correlationId = MDC.get(HeaderConstants.MDC_CORRELATION_ID);
                    if (correlationId != null && !correlationId.isBlank()) {
                        request.getHeaders().set(HeaderConstants.CORRELATION_ID, correlationId);
                    }
                    return execution.execute(request, body);
                })
                .build();
    }
}
