package com.cinema.booking.common.util;

import com.cinema.booking.common.dto.PageMeta;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public final class PaginationUtil {

    public static final int DEFAULT_PAGE = 1;
    public static final int DEFAULT_LIMIT = 20;
    public static final int MAX_LIMIT = 50;

    private PaginationUtil() {
    }

    public static Pageable toPageable(Integer page, Integer limit) {
        return toPageable(page, limit, Sort.unsorted());
    }

    public static Pageable toPageable(Integer page, Integer limit, Sort sort) {
        int safePage = (page == null || page < 1) ? DEFAULT_PAGE : page;
        int safeLimit = (limit == null || limit < 1) ? DEFAULT_LIMIT : Math.min(limit, MAX_LIMIT);
        return PageRequest.of(safePage - 1, safeLimit, sort);
    }

    public static PageMeta toMeta(Page<?> pageResult) {
        return new PageMeta(pageResult.getNumber() + 1, pageResult.getSize(), pageResult.getTotalElements());
    }
}
