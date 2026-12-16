package com.thechasingdream.codertest.utils;

/**
 * 分页参数规范化：限制单页大小，避免大 pageSize 触发全表扫描。
 */
public final class PageUtils {

    /** 单页最大条数 */
    public static final long MAX_PAGE_SIZE = 100L;

    /** pageSize 不合法（<= 0）时的默认值 */
    private static final long DEFAULT_PAGE_SIZE = 10L;

    private PageUtils() {
    }

    public static long normalizeCurrent(long current) {
        return current < 1 ? 1 : current;
    }

    public static long normalizePageSize(long pageSize) {
        if (pageSize < 1) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, MAX_PAGE_SIZE);
    }
}
