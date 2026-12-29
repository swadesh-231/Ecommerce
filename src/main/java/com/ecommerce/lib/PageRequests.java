package com.ecommerce.lib;

import com.ecommerce.exception.APIException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.Set;

public final class PageRequests {
    private static final int MAX_PAGE_SIZE = 100;

    private PageRequests() {
    }

    public static PageRequest of(int pageNumber, int pageSize, String sortBy, String sortOrder,
                                 Set<String> sortableFields) {
        if (pageNumber < 0 || pageSize < 1 || pageSize > MAX_PAGE_SIZE) {
            throw new APIException("pageNumber must be 0 or more and pageSize between 1 and " + MAX_PAGE_SIZE);
        }
        if (!sortableFields.contains(sortBy)) {
            throw new APIException("Cannot sort by: " + sortBy);
        }
        Sort.Direction direction = sortOrder.equalsIgnoreCase("desc") ? Sort.Direction.DESC : Sort.Direction.ASC;
        return PageRequest.of(pageNumber, pageSize, Sort.by(direction, sortBy));
    }
}
