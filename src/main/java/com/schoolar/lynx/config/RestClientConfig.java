package com.schoolar.lynx.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Configuration
public class RestClientConfig {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(15);
    static final String INTERNAL_TOKEN_HEADER = "X-Internal-Token";

    @Bean
    public RestClient.Builder restClientBuilder() {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(CONNECT_TIMEOUT);
        requestFactory.setReadTimeout(READ_TIMEOUT);
        return RestClient.builder().requestFactory(requestFactory);
    }

    @Bean
    @Primary
    public RestClient restClient(RestClient.Builder builder) {
        return builder.build();
    }

    /**
     * Cliente da correção de redação: a IA leva mais tempo que a classificação,
     * então o tempo de leitura é próprio e não altera o cliente padrão.
     */
    @Bean
    public RestClient essayCorrectionRestClient(
            @Value("${integration.essay-correction-ai.read-timeout:60s}") Duration readTimeout,
            @Value("${integration.essay-correction-ai.token}") String token
    ) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(CONNECT_TIMEOUT);
        requestFactory.setReadTimeout(readTimeout);
        return essayCorrectionBuilder(token).requestFactory(requestFactory).build();
    }

    /**
     * O serviço de correção só aceita chamadas com o token interno, para que a chave da IA
     * não possa ser usada por quem descobrir a URL.
     */
    static RestClient.Builder essayCorrectionBuilder(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalStateException("integration.essay-correction-ai.token não está configurado");
        }
        return RestClient.builder().defaultHeader(INTERNAL_TOKEN_HEADER, token);
    }
}
