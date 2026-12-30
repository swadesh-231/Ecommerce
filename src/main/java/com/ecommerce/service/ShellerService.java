package com.ecommerce.service;

import com.ecommerce.dto.CategoryResponse;
import com.ecommerce.dto.OrderResponse;
import com.ecommerce.dto.PageResponse;
import com.ecommerce.dto.ProductRequest;
import com.ecommerce.dto.ProductResponse;
import com.ecommerce.entity.User;
import com.ecommerce.entity.enums.OrderStatus;
import org.springframework.web.multipart.MultipartFile;

public interface ShellerService {
    PageResponse<CategoryResponse> getCategories(int pageNumber, int pageSize, String sortBy, String sortOrder);

    ProductResponse createProduct(ProductRequest request, MultipartFile image, User seller);

    PageResponse<ProductResponse> getProducts(User seller, int pageNumber, int pageSize,
                                              String sortBy, String sortOrder);

    ProductResponse getProduct(Long productId, User seller);

    ProductResponse updateProduct(Long productId, ProductRequest request, MultipartFile image, User seller);

    ProductResponse updateProductImage(Long productId, MultipartFile image, User seller);

    String deleteProduct(Long productId, User seller);

    PageResponse<OrderResponse> getOrders(User seller, int pageNumber, int pageSize, String sortBy, String sortOrder);

    OrderResponse updateOrderStatus(Long orderId, OrderStatus status, User seller);
}
