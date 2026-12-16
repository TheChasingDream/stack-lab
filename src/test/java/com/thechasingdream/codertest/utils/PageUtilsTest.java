package com.thechasingdream.codertest.utils;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PageUtilsTest {

    @Test
    void normalizesCurrent() {
        assertEquals(1, PageUtils.normalizeCurrent(0));
        assertEquals(1, PageUtils.normalizeCurrent(-5));
        assertEquals(3, PageUtils.normalizeCurrent(3));
    }

    @Test
    void normalizesPageSize() {
        assertEquals(1, PageUtils.normalizePageSize(1));
        assertEquals(10, PageUtils.normalizePageSize(0));
        assertEquals(10, PageUtils.normalizePageSize(-1));
        assertEquals(10, PageUtils.normalizePageSize(10));
        assertEquals(PageUtils.MAX_PAGE_SIZE, PageUtils.normalizePageSize(100000));
    }
}
