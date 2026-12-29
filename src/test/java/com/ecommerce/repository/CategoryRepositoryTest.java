package com.ecommerce.repository;

import com.ecommerce.entity.Category;
import com.ecommerce.entity.Product;
import com.ecommerce.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class CategoryRepositoryTest {

    @Autowired
    private CategoryRepository categoryRepository;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private UserRepository userRepository;

    @Test
    void findsAnExistingNameIgnoringCase() {
        categoryRepository.save(category("Books"));

        assertThat(categoryRepository.existsByCategoryNameIgnoreCase("bOOKS")).isTrue();
        assertThat(categoryRepository.existsByCategoryNameIgnoreCase("Games")).isFalse();
    }

    @Test
    void duplicateCheckOnUpdateSkipsTheCategoryItself() {
        Category books = categoryRepository.save(category("Books"));
        Category games = categoryRepository.save(category("Games"));

        assertThat(categoryRepository
                .existsByCategoryNameIgnoreCaseAndCategoryIdNot("BOOKS", books.getCategoryId())).isFalse();
        assertThat(categoryRepository
                .existsByCategoryNameIgnoreCaseAndCategoryIdNot("books", games.getCategoryId())).isTrue();
    }

    @Test
    void knowsWhetherACategoryHasProducts() {
        Category books = categoryRepository.save(category("Books"));
        Category games = categoryRepository.save(category("Games"));
        User seller = userRepository.save(new User("seller", "seller@example.com", "encoded"));
        productRepository.save(Product.builder()
                .productName("Novel")
                .description("A long story")
                .quantity(1)
                .price(BigDecimal.TEN)
                .specialPrice(BigDecimal.TEN)
                .category(books)
                .user(seller)
                .build());

        assertThat(productRepository.existsByCategory(books)).isTrue();
        assertThat(productRepository.existsByCategory(games)).isFalse();
    }

    private static Category category(String name) {
        return Category.builder().categoryName(name).build();
    }
}
