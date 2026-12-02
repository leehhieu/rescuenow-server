package com.example.rescueserver.common;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.rescueserver.common.error.ApiException;
import com.example.rescueserver.common.error.ErrorCode;
import com.example.rescueserver.common.error.GlobalExceptionHandler;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Mọi loại lỗi đều ra đúng dạng {code, message, details} (NFR-07) — test đơn vị, không dựng cả context. */
class GlobalExceptionHandlerTest {

    record Body(String name) {
    }

    @RestController
    static class ThrowingController {

        @PostMapping("/echo")
        Body echo(@RequestBody Body body) {
            return body;
        }

        @GetMapping("/boom")
        void boom() {
            throw new IllegalStateException("bí mật nội bộ: mật khẩu DB = abc");
        }

        @GetMapping("/api-error")
        void apiError() {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy yêu cầu cứu hộ");
        }

        @GetMapping("/duplicate")
        void duplicate() {
            throw new DataIntegrityViolationException("Duplicate entry '0911111111' for key 'users.phone'");
        }

        @GetMapping("/concurrent")
        void concurrent() {
            throw new ObjectOptimisticLockingFailureException(Object.class, 1L);
        }
    }

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new ThrowingController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void brokenJson_returns400MalformedRequest() throws Exception {
        mvc.perform(post("/echo").contentType(MediaType.APPLICATION_JSON).content("{\"name\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"))
                .andExpect(jsonPath("$.message").value("Yêu cầu không đúng định dạng"))
                .andExpect(jsonPath("$.details").value(nullValue()));
    }

    @Test
    void unexpectedError_returns500WithoutLeakingInternals() throws Exception {
        mvc.perform(get("/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("Đã có lỗi xảy ra, vui lòng thử lại sau"))
                .andExpect(content().string(not(containsString("bí mật"))))
                .andExpect(content().string(not(containsString("IllegalStateException"))))
                .andExpect(content().string(not(containsString("at com."))));
    }

    @Test
    void apiException_keepsCodeAndCustomMessage() throws Exception {
        mvc.perform(get("/api-error"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy yêu cầu cứu hộ"));
    }

    @Test
    void dataIntegrityViolation_returns409Duplicate() throws Exception {
        mvc.perform(get("/duplicate"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE"))
                .andExpect(content().string(not(containsString("users.phone"))));
    }

    @Test
    void optimisticLock_returns409ConcurrentUpdate() throws Exception {
        mvc.perform(get("/concurrent"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONCURRENT_UPDATE"));
    }

    @Test
    void unsupportedMethod_keepsHttpStatusAndErrorShape() throws Exception {
        mvc.perform(post("/boom"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }
}
