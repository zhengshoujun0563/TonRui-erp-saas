package com.tonrui.erp.common.api;

import java.util.List;

public record PageResult<T>(
        List<T> items,
        long total,
        long page,
        long size
) {}
