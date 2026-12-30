package com.ecommerce.service;

import com.ecommerce.dto.PageResponse;
import com.ecommerce.dto.ProductRequest;
import com.ecommerce.dto.ProductResponse;
import com.ecommerce.entity.User;
import org.springframework.web.multipart.MultipartFile;

public interface ProductService {
    ProductResponse createProduct(ProductRequest request, User seller);

    PageResponse<ProductResponse> getAllProducts(String keyword, String category, int pageNumber, int pageSize,
                                                 String sortBy, String sortOrder);

    PageResponse<ProductResponse> getProductsByCategory(Long categoryId, int pageNumber, int pageSize,
                                                        String sortBy, String sortOrder);

    PageResponse<ProductResponse> getSellerProducts(User seller, int pageNumber, int pageSize,
                                                    String sortBy, String sortOrder);

    ProductResponse getProduct(Long productId, User user);

    ProductResponse getProductById(Long productId);

    ProductResponse updateProduct(Long productId, ProductRequest request, User user);

    ProductResponse updateProductImage(Long productId, MultipartFile image, User user);

    String deleteProduct(Long productId, User user);
}
