package com.nexumcraft.platform;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 验证应用健康检查端点可用于基础存活探测。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class HealthEndpointTest {
    @Autowired
    private MockMvc mockMvc;

    /**
     * 验证 Actuator 健康端点返回 UP。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     * @throws Exception 当 MockMvc 请求失败时抛出
     */
    @Test
    void shouldExposeUpHealthStatus() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
