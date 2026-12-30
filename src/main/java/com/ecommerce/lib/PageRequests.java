package com.ecommerce.lib;

import com.ecommerce.exception.InvalidRequestParameterException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.Set;

public final class PageRequests {
    private static final int MAX_PAGE_SIZE = 100;

    private PageRequests() {
    }

    public static PageRequest of(int pageNumber, int pageSize, String sortBy, String sortOrder,
                                 Set<String> sortableFields) {
        if (pageNumber < 0) {
            throw new InvalidRequestParameterException("pageNumber", String.valueOf(pageNumber), "it must be 0 or more");
        }
        if (pageSize < 1 || pageSize > MAX_PAGE_SIZE) {
            throw new InvalidRequestParameterException(
                    "pageSize", String.valueOf(pageSize), "it must be between 1 and " + MAX_PAGE_SIZE);
        }
        if (!sortableFields.contains(sortBy)) {
            throw new InvalidRequestParameterException("sortBy", sortBy, "it is not a sortable field");
        }
        Sort.Direction direction = sortOrder.equalsIgnoreCase("desc") ? Sort.Direction.DESC : Sort.Direction.ASC;
        return PageRequest.of(pageNumber, pageSize, Sort.by(direction, sortBy));
    }
}
