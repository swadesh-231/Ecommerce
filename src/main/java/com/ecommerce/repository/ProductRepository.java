package com.ecommerce.repository;

import com.ecommerce.entity.Category;
import com.ecommerce.entity.Product;
import com.ecommerce.entity.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {
    Page<Product> findByUser(User user, Pageable pageDetails);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.productId in :productIds order by p.productId")
    List<Product> findAllForUpdate(@Param("productIds") Collection<Long> productIds);

    boolean existsByCategory(Category category);

    boolean existsByCategoryAndProductNameIgnoreCase(Category category, String productName);

    boolean existsByCategoryAndProductNameIgnoreCaseAndProductIdNot(Category category, String productName,
                                                                    Long productId);
}