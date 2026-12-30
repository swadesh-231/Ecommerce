package com.ecommerce.service;

import com.ecommerce.dto.CategoryRequest;
import com.ecommerce.dto.CategoryResponse;
import com.ecommerce.dto.PageResponse;
import com.ecommerce.entity.Category;
import com.ecommerce.exception.InvalidRequestParameterException;
import com.ecommerce.exception.ResourceAlreadyExistsException;
import com.ecommerce.exception.ResourceInUseException;
import com.ecommerce.exception.ResourceNotFoundException;
import com.ecommerce.mapper.CategoryMapperImpl;
import com.ecommerce.repository.CategoryRepository;
import com.ecommerce.repository.ProductRepository;
import com.ecommerce.service.impl.CategoryServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private ProductRepository productRepository;

    private CategoryService categoryService;

    @BeforeEach
    void setUp() {
        categoryService = new CategoryServiceImpl(categoryRepository, productRepository, new CategoryMapperImpl());
    }

    @Test
    void getAllCategoriesReturnsTheRequestedPage() {
        PageRequest pageRequest = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "categoryName"));
        when(categoryRepository.findAll(pageRequest))
                .thenReturn(new PageImpl<>(List.of(category(1L, "Books")), pageRequest, 1));

        PageResponse<CategoryResponse> response = categoryService.getAllCategories(0, 10, "categoryName", "desc");

        assertThat(response.content()).containsExactly(new CategoryResponse(1L, "Books"));
        assertThat(response.totalElements()).isEqualTo(1);
    }

    @Test
    void getAllCategoriesRejectsBadPagingAndSorting() {
        assertThatThrownBy(() -> categoryService.getAllCategories(-1, 10, "categoryId", "asc"))
                .isInstanceOf(InvalidRequestParameterException.class);
        assertThatThrownBy(() -> categoryService.getAllCategories(0, 0, "categoryId", "asc"))
                .isInstanceOf(InvalidRequestParameterException.class);
        assertThatThrownBy(() -> categoryService.getAllCategories(0, 10, "password", "asc"))
                .isInstanceOf(InvalidRequestParameterException.class);
        verifyNoInteractions(categoryRepository);
    }

    @Test
    void createCategorySaves() {
        when(categoryRepository.save(any(Category.class))).thenAnswer(invocation -> {
            Category saved = invocation.getArgument(0);
            saved.setCategoryId(1L);
            return saved;
        });

        CategoryResponse response = categoryService.createCategory(new CategoryRequest("  Books  "));

        assertThat(response).isEqualTo(new CategoryResponse(1L, "Books"));
    }

    @Test
    void createCategoryRejectsADuplicateName() {
        when(categoryRepository.existsByCategoryNameIgnoreCase("Books")).thenReturn(true);

        assertThatThrownBy(() -> categoryService.createCategory(new CategoryRequest("Books")))
                .isInstanceOf(ResourceAlreadyExistsException.class);
        verify(categoryRepository, never()).save(any(Category.class));
    }

    @Test
    void updateCategoryRenames() {
        Category existing = category(1L, "Books");
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(existing));

        CategoryResponse response = categoryService.updateCategory(1L, new CategoryRequest("Novels"));

        assertThat(response).isEqualTo(new CategoryResponse(1L, "Novels"));
        assertThat(existing.getCategoryName()).isEqualTo("Novels");
    }

    @Test
    void updateCategoryRejectsAnotherCategorysName() {
        Category existing = category(1L, "Books");
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(categoryRepository.existsByCategoryNameIgnoreCaseAndCategoryIdNot("Games", 1L)).thenReturn(true);

        assertThatThrownBy(() -> categoryService.updateCategory(1L, new CategoryRequest("Games")))
                .isInstanceOf(ResourceAlreadyExistsException.class);
        assertThat(existing.getCategoryName()).isEqualTo("Books");
    }

    @Test
    void updateCategoryFailsWhenItDoesNotExist() {
        when(categoryRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> categoryService.updateCategory(99L, new CategoryRequest("Novels")))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Category not found with categoryId: 99");
    }

    @Test
    void deleteCategoryDeletesAnEmptyCategory() {
        Category existing = category(1L, "Books");
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(existing));

        String message = categoryService.deleteCategory(1L);

        verify(categoryRepository).delete(existing);
        assertThat(message).isEqualTo("Category deleted successfully with categoryId: 1");
    }

    @Test
    void deleteCategoryKeepsACategoryThatHasProducts() {
        Category existing = category(1L, "Books");
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(productRepository.existsByCategory(existing)).thenReturn(true);

        assertThatThrownBy(() -> categoryService.deleteCategory(1L))
                .isInstanceOf(ResourceInUseException.class);
        verify(categoryRepository, never()).delete(any(Category.class));
    }

    private static Category category(Long id, String name) {
        return Category.builder().categoryId(id).categoryName(name).build();
    }
}
