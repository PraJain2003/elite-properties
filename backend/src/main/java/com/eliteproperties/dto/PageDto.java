package com.eliteproperties.dto;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.data.domain.Page;

/** Pagination block shared by every list endpoint. Extra count keys keep older clients working. */
public final class PageDto {
    private PageDto() {}

    public static Map<String, Object> of(Page<?> page, int pageNumber, int limit, String totalKey) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("currentPage", pageNumber);
        m.put("limit", limit);
        m.put("total", page.getTotalElements());
        if (totalKey != null) m.put(totalKey, page.getTotalElements());
        m.put("totalPages", page.getTotalPages());
        m.put("hasNextPage", page.hasNext());
        m.put("hasPreviousPage", pageNumber > 1);
        return m;
    }
}
