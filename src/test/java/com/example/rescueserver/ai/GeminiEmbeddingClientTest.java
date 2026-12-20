package com.example.rescueserver.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

class GeminiEmbeddingClientTest {

    private static final String URL = "https://gemini.test/v1beta/models/embed-test:batchEmbedContents";
    private static final String KEY = "test-key-123";

    private MockRestServiceServer server;
    private GeminiEmbeddingClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new GeminiEmbeddingClient(builder, JsonMapper.builder().build(), "https://gemini.test", KEY,
                "embed-test", 4);
    }

    @Test
    void batch_sendsOneRequestPerText_keyInHeader_andNormalizesVectors() {
        server.expect(requestTo(URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(GeminiLlmClient.API_KEY_HEADER, KEY))
                .andExpect(jsonPath("$.requests.length()").value(2))
                .andExpect(jsonPath("$.requests[0].model").value("models/embed-test"))
                .andExpect(jsonPath("$.requests[0].content.parts[0].text").value("thủng lốp"))
                .andExpect(jsonPath("$.requests[1].outputDimensionality").value(4))
                .andRespond(withSuccess("""
                        {"embeddings": [{"values": [3, 4, 0, 0]}, {"values": [0, 0, 0, 2]}]}
                        """, MediaType.APPLICATION_JSON));

        List<float[]> vectors = client.embed(List.of("thủng lốp", "hết xăng"));

        assertThat(vectors.get(0)).containsExactly(0.6f, 0.8f, 0f, 0f);
        assertThat(vectors.get(1)).containsExactly(0f, 0f, 0f, 1f);
        server.verify();
    }

    @Test
    void errors_mapToFallbackReasons() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        assertThatThrownBy(() -> client.embed(List.of("a")))
                .isInstanceOfSatisfying(LlmUnavailableException.class,
                        e -> assertThat(e.reason()).isEqualTo(FallbackReason.HTTP_ERROR));

        server.reset();
        server.expect(requestTo(URL)).andRespond(withSuccess("{\"embeddings\": []}", MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> client.embed(List.of("a")))
                .isInstanceOfSatisfying(LlmUnavailableException.class,
                        e -> assertThat(e.reason()).isEqualTo(FallbackReason.INVALID_RESPONSE));
    }
}
