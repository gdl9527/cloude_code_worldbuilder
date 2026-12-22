package com.worldbuilder.ai;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Two RestClient builders:
 * - aiProviderBuilder: calls the OpenAI-compatible images API (base URL + auth).
 * - aiDownloadBuilder: plain client for downloading the generated image bytes
 *   (never sends the API key to the CDN).
 * Clients are built per request so tests can bind MockRestServiceServer to the builders.
 */
@Configuration
@EnableConfigurationProperties(AiProperties.class)
public class AiConfig {

    private static SimpleClientHttpRequestFactory timeoutFactory() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        // Image generation/editing can take minutes.
        factory.setReadTimeout(Duration.ofSeconds(300));
        return factory;
    }

    @Bean
    @Primary // the DashScope auto-configuration injects a single RestClient.Builder
    @Qualifier("aiProviderBuilder")
    public RestClient.Builder aiProviderBuilder(AiProperties props) {
        // No Authorization header here: the effective key (request > saved > env)
        // is resolved per request by AiImageService.
        return RestClient.builder()
                .baseUrl(props.getBaseUrl())
                .requestFactory(timeoutFactory());
    }

    @Bean
    @Qualifier("aiDownloadBuilder")
    public RestClient.Builder aiDownloadBuilder() {
        return RestClient.builder().requestFactory(timeoutFactory());
    }
}
