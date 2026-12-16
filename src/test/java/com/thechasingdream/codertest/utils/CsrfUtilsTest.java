package com.thechasingdream.codertest.utils;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CsrfUtilsTest {

    @Test
    void generatesUniqueUrlSafeTokens() {
        Set<String> tokens = new HashSet<>();
        for (int i = 0; i < 100; i++) {
            String token = CsrfUtils.generateToken();
            assertTrue(token.length() >= 40, "Token 长度不足: " + token);
            assertFalse(token.contains("+") || token.contains("/") || token.contains("="),
                    "Token 应为 URL 安全字符: " + token);
            tokens.add(token);
        }
        assertTrue(tokens.size() == 100, "连续生成的 Token 不应重复");
    }

    @Test
    void matchesOnlyIdenticalTokens() {
        String token = CsrfUtils.generateToken();
        assertTrue(CsrfUtils.matches(token, token));
        assertFalse(CsrfUtils.matches(token, token + "x"));
        assertFalse(CsrfUtils.matches(token, null));
        assertFalse(CsrfUtils.matches(null, token));
        assertFalse(CsrfUtils.matches(null, null));
    }
}
