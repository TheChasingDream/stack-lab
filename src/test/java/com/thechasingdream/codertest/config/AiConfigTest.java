package com.thechasingdream.codertest.config;

import com.alibaba.dashscope.protocol.ConnectionConfigurations;
import com.alibaba.dashscope.utils.Constants;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AiConfigTest {

    @Test
    void writesTimeoutIntoDashScopeConnectionConfigurations() {
        ConnectionConfigurations previous = Constants.connectionConfigurations;
        try {
            AiConfig config = new AiConfig();
            ReflectionTestUtils.setField(config, "timeout", Duration.ofSeconds(75));

            config.configureDashScopeHttpTimeouts();

            assertEquals(Duration.ofSeconds(75), Constants.connectionConfigurations.getReadTimeout());
            assertEquals(Duration.ofSeconds(75), Constants.connectionConfigurations.getWriteTimeout());
            assertEquals(Duration.ofSeconds(10), Constants.connectionConfigurations.getConnectTimeout());
        } finally {
            Constants.connectionConfigurations = previous;
        }
    }
}
