package com.rural.tourism.common;

import com.rural.tourism.config.TraceIdFilter;
import com.rural.tourism.dto.SpotCreateRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new DummyController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new TraceIdFilter())
                .build();
    }

    @Test
    void unknownException_sanitizedWithoutLeakingInternalSqlAndIncludesTraceId() throws Exception {
        mockMvc.perform(get("/test/crash"))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Trace-Id"))
                .andExpect(jsonPath("$.code").value(500))
                .andExpect(jsonPath("$.traceId", not(emptyOrNullString())))
                .andExpect(jsonPath("$.message", not(containsString("SELECT"))))
                .andExpect(jsonPath("$.message", not(containsString("sys_user"))))
                .andExpect(jsonPath("$.message", containsString("追踪码")));
    }

    @Test
    void validationAndUnknownFields_validatedCleanlyWithoutBindingEntity() throws Exception {
        mockMvc.perform(post("/test/spot")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoryId\":1,\"name\":\"\",\"coverImg\":\"/a.jpg\",\"address\":\"addr\",\"viewCount\":99999}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value("景点名称不能为空"));
    }

    @RestController
    static class DummyController {
        @GetMapping("/test/crash")
        public Result<Void> crash() {
            throw new RuntimeException("SQL syntax error near SELECT * FROM sys_user");
        }

        @PostMapping("/test/spot")
        public Result<SpotCreateRequest> spot(@Valid @RequestBody SpotCreateRequest req) {
            return Result.ok(req);
        }
    }
}
