package com.ecommerce.service.impl;

import com.ecommerce.dto.CategoryResponse;
import com.ecommerce.dto.PageResponse;
import com.ecommerce.dto.ProductRequest;
import com.ecommerce.dto.ProductResponse;
import com.ecommerce.entity.User;
import com.ecommerce.service.CategoryService;
import com.ecommerce.service.ProductService;
import com.ecommerce.service.ShellerService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class ShellerServiceImpl implements ShellerService {
    private final CategoryService categoryService;
    private final ProductService productService;

    @Override
    public PageResponse<CategoryResponse> getCategories(int pageNumber, int pageSize, String sortBy,
                                                        String sortOrder) {
        return categoryService.getAllCategories(pageNumber, pageSize, sortBy, sortOrder);
    }

    @Override
    @Transactional
    public ProductResponse createProduct(ProductRequest request, MultipartFile image, User seller) {
        ProductResponse created = productService.createProduct(request, seller);
        return productService.updateProductImage(created.productId(), image, seller);
    }

    @Override
    public PageResponse<ProductResponse> getProducts(User seller, int pageNumber, int pageSize,
                                                     String sortBy, String sortOrder) {
        return productService.getSellerProducts(seller, pageNumber, pageSize, sortBy, sortOrder);
    }

    @Override
    public ProductResponse getProduct(Long productId, User seller) {
        return productService.getProduct(productId, seller);
    }

    @Override
    @Transactional
    public ProductResponse updateProduct(Long productId, ProductRequest request, MultipartFile image, User seller) {
        ProductResponse updated = productService.updateProduct(productId, request, seller);
        if (image == null || image.isEmpty()) {
            return updated;
        }
        return productService.updateProductImage(productId, image, seller);
    }

    @Override
    public String deleteProduct(Long productId, User seller) {
        return productService.deleteProduct(productId, seller);
    }
}
