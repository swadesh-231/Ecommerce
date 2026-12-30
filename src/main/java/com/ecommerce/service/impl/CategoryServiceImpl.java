package com.ecommerce.service.impl;

import com.ecommerce.dto.CategoryRequest;
import com.ecommerce.dto.CategoryResponse;
import com.ecommerce.dto.PageResponse;
import com.ecommerce.entity.Category;
import com.ecommerce.exception.ResourceAlreadyExistsException;
import com.ecommerce.exception.ResourceInUseException;
import com.ecommerce.exception.ResourceNotFoundException;
import com.ecommerce.lib.PageRequests;
import com.ecommerce.mapper.CategoryMapper;
import com.ecommerce.repository.CategoryRepository;
import com.ecommerce.repository.ProductRepository;
import com.ecommerce.service.CategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategoryServiceImpl implements CategoryService {
    private static final Set<String> SORTABLE_FIELDS = Set.of("categoryId", "categoryName");

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final CategoryMapper categoryMapper;

    @Override
    public PageResponse<CategoryResponse> getAllCategories(int pageNumber, int pageSize,
                                                           String sortBy, String sortOrder) {
        PageRequest pageRequest = PageRequests.of(pageNumber, pageSize, sortBy, sortOrder, SORTABLE_FIELDS);
        return PageResponse.of(categoryRepository.findAll(pageRequest).map(categoryMapper::toResponse));
    }

    @Override
    @Transactional
    public CategoryResponse createCategory(CategoryRequest request) {
        if (categoryRepository.existsByCategoryNameIgnoreCase(request.categoryName())) {
            throw new ResourceAlreadyExistsException("Category", "categoryName", request.categoryName());
        }
        return categoryMapper.toResponse(categoryRepository.save(categoryMapper.toEntity(request)));
    }

    @Override
    @Transactional
    public CategoryResponse updateCategory(Long categoryId, CategoryRequest request) {
        Category category = findCategory(categoryId);
        if (categoryRepository.existsByCategoryNameIgnoreCaseAndCategoryIdNot(request.categoryName(), categoryId)) {
            throw new ResourceAlreadyExistsException("Category", "categoryName", request.categoryName());
        }
        categoryMapper.updateEntity(request, category);
        return categoryMapper.toResponse(category);
    }

    @Override
    @Transactional
    public String deleteCategory(Long categoryId) {
        Category category = findCategory(categoryId);
        if (productRepository.existsByCategory(category)) {
            throw new ResourceInUseException("Category", "categoryId", categoryId, "one or more products");
        }
        categoryRepository.delete(category);
        return "Category deleted successfully with categoryId: " + categoryId;
    }

    private Category findCategory(Long categoryId) {
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category", "categoryId", categoryId));
    }
}
