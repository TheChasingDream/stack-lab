package com.thechasingdream.codertest;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * 集成测试：需要本地 MySQL、Redis 与 API-KEY 环境变量，默认不随 mvn test 运行。
 */
@Tag("integration")
@SpringBootTest
class CoderTestBackendApplicationTests {

    @Test
    void contextLoads() {
    }

}
