package com.ecommerce.repository;

import com.ecommerce.entity.Category;
import com.ecommerce.entity.Product;
import com.ecommerce.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {
    Page<Product> findByUser(User user, Pageable pageDetails);

    boolean existsByCategory(Category category);

    boolean existsByCategoryAndProductNameIgnoreCase(Category category, String productName);

    boolean existsByCategoryAndProductNameIgnoreCaseAndProductIdNot(Category category, String productName,
                                                                    Long productId);
}