package com.schoolar.lynx.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class RestClientConfigTest {

    private static final String URL = "http://essay-ai.test/api/essay/correct";

    @Test
    void essayCorrectionClientShouldSendInternalToken() {
        RestClient.Builder builder = RestClientConfig.essayCorrectionBuilder("secret-token");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        server.expect(requestTo(URL))
                .andExpect(header(RestClientConfig.INTERNAL_TOKEN_HEADER, "secret-token"))
                .andRespond(withSuccess());

        builder.build().post().uri(URL).retrieve().toBodilessEntity();

        server.verify();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void essayCorrectionClientShouldRequireToken(String token) {
        assertThrows(IllegalStateException.class, () -> RestClientConfig.essayCorrectionBuilder(token));
    }
}
