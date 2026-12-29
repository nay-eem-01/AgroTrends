package com.project.agriculturalblogapplication.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.agriculturalblogapplication.common.model.response.ApiError;
import com.project.agriculturalblogapplication.common.model.response.ApiResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration",
        "management.endpoint.health.group.readiness.include=readinessState"
})
@AutoConfigureMockMvc
class FoundationHttpTest {

    @Test
    void exposesReadinessWithoutHealthDetails(@Autowired MockMvc mvc) throws Exception {
        mvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());
    }

    @Test
    void deniesOtherRoutes(@Autowired MockMvc mvc) throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isForbidden());
        mvc.perform(get("/api/user/me")).andExpect(status().isForbidden());
    }

    @Test
    void preservesTheErrorEnvelope(@Autowired ObjectMapper mapper) throws Exception {
        var response = new ApiResponse<>("INTERNAL_SERVER_ERROR", "Something went wrong.",
                new ApiError("example-error"), false);

        assertThat(mapper.readTree(mapper.writeValueAsString(response))).isEqualTo(mapper.readTree("""
                {"status":"INTERNAL_SERVER_ERROR","message":"Something went wrong.",
                 "payload":{"errorId":"example-error"},"success":false}
                """));
    }
}
