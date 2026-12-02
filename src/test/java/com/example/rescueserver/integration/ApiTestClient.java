package com.example.rescueserver.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import com.jayway.jsonpath.JsonPath;

import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * Gọi API như app thật (MockMvc, JSON, Bearer token) để luồng tích hợp đọc như kịch bản:
 * {@code api.post(...).expect(201).json("$.status")}. Không chạm repository — mọi bước đi qua HTTP.
 */
public class ApiTestClient {

    private final MockMvc mvc;

    public ApiTestClient(MockMvc mvc) {
        this.mvc = mvc;
    }

    /** Kết quả một lời gọi: mã HTTP + thân JSON, đọc trường bằng JsonPath. */
    public record Response(int status, String body) {

        public Response expect(int expectedStatus) {
            assertThat(status).as("HTTP status, body = %s", body).isEqualTo(expectedStatus);
            return this;
        }

        public <T> T json(String path) {
            return JsonPath.read(body, path);
        }

        public long id() {
            return longAt("$.id");
        }

        public long longAt(String path) {
            return ((Number) json(path)).longValue();
        }

        public double doubleAt(String path) {
            return ((Number) json(path)).doubleValue();
        }
    }

    public Response get(String path, String token) {
        return send(MockMvcRequestBuilders.get(path), token, null);
    }

    public Response post(String path, String token, String json) {
        return send(MockMvcRequestBuilders.post(path), token, json);
    }

    /** Đăng ký tài khoản USER qua API công khai. */
    public Response registerUser(String fullName, String phone, String password) {
        return post("/api/auth/register", null, """
                {"fullName": "%s", "phone": "%s", "email": null, "password": "%s"}
                """.formatted(fullName, phone, password)).expect(201);
    }

    /** Đăng nhập bằng SĐT + mật khẩu, trả JWT. */
    public String login(String phone, String password) {
        return post("/api/auth/login", null, """
                {"phone": "%s", "password": "%s"}
                """.formatted(phone, password)).expect(200).json("$.token");
    }

    private Response send(MockHttpServletRequestBuilder request, String token, String json) {
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        try {
            MockHttpServletResponse response = mvc.perform(request).andReturn().getResponse();
            return new Response(response.getStatus(), response.getContentAsString(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException("Gọi API thất bại: " + e.getMessage(), e);
        }
    }
}
