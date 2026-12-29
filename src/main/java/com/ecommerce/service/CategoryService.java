package com.ecommerce.service;

import com.ecommerce.dto.CategoryRequest;
import com.ecommerce.dto.CategoryResponse;
import com.ecommerce.dto.PageResponse;

public interface CategoryService {
    PageResponse<CategoryResponse> getAllCategories(int pageNumber, int pageSize, String sortBy, String sortOrder);

    CategoryResponse createCategory(CategoryRequest request);

    CategoryResponse updateCategory(Long categoryId, CategoryRequest request);

    String deleteCategory(Long categoryId);
}
