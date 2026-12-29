package com.ecommerce.controller;

import com.ecommerce.constants.AppConstants;
import com.ecommerce.dto.PageResponse;
import com.ecommerce.dto.ProductRequest;
import com.ecommerce.dto.ProductResponse;
import com.ecommerce.entity.User;
import com.ecommerce.lib.AuthUtil;
import com.ecommerce.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequiredArgsConstructor
public class ProductController {
    private final AuthUtil authUtil;
    private final ProductService productService;

    @PostMapping({"/admin/products", "/seller/products"})
    public ResponseEntity<ProductResponse> createProduct(@Valid @RequestBody ProductRequest request) {
        User user = authUtil.loggedInUser();
        return new ResponseEntity<>(productService.createProduct(request, user), HttpStatus.CREATED);
    }

    @GetMapping("/public/products")
    public ResponseEntity<PageResponse<ProductResponse>> getAllProducts(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = AppConstants.PAGE_NUMBER) int pageNumber,
            @RequestParam(defaultValue = AppConstants.PAGE_SIZE) int pageSize,
            @RequestParam(defaultValue = AppConstants.SORT_PRODUCTS_BY) String sortBy,
            @RequestParam(defaultValue = AppConstants.SORT_DIR) String sortOrder) {
        return ResponseEntity.ok(productService.getAllProducts(
                keyword, category, pageNumber, pageSize, sortBy, sortOrder));
    }

    @GetMapping("/public/categories/{categoryId}/products")
    public ResponseEntity<PageResponse<ProductResponse>> getProductsByCategory(
            @PathVariable Long categoryId,
            @RequestParam(defaultValue = AppConstants.PAGE_NUMBER) int pageNumber,
            @RequestParam(defaultValue = AppConstants.PAGE_SIZE) int pageSize,
            @RequestParam(defaultValue = AppConstants.SORT_PRODUCTS_BY) String sortBy,
            @RequestParam(defaultValue = AppConstants.SORT_DIR) String sortOrder) {
        return ResponseEntity.ok(productService.getProductsByCategory(
                categoryId, pageNumber, pageSize, sortBy, sortOrder));
    }

    @GetMapping("/public/products/keyword/{keyword}")
    public ResponseEntity<PageResponse<ProductResponse>> getProductsByKeyword(
            @PathVariable String keyword,
            @RequestParam(defaultValue = AppConstants.PAGE_NUMBER) int pageNumber,
            @RequestParam(defaultValue = AppConstants.PAGE_SIZE) int pageSize,
            @RequestParam(defaultValue = AppConstants.SORT_PRODUCTS_BY) String sortBy,
            @RequestParam(defaultValue = AppConstants.SORT_DIR) String sortOrder) {
        return ResponseEntity.ok(productService.getAllProducts(
                keyword, null, pageNumber, pageSize, sortBy, sortOrder));
    }

    @GetMapping("/admin/products")
    public ResponseEntity<PageResponse<ProductResponse>> getAllProductsForAdmin(
            @RequestParam(defaultValue = AppConstants.PAGE_NUMBER) int pageNumber,
            @RequestParam(defaultValue = AppConstants.PAGE_SIZE) int pageSize,
            @RequestParam(defaultValue = AppConstants.SORT_PRODUCTS_BY) String sortBy,
            @RequestParam(defaultValue = AppConstants.SORT_DIR) String sortOrder) {
        return ResponseEntity.ok(productService.getAllProducts(
                null, null, pageNumber, pageSize, sortBy, sortOrder));
    }

    @GetMapping("/seller/products")
    public ResponseEntity<PageResponse<ProductResponse>> getAllProductsForSeller(
            @RequestParam(defaultValue = AppConstants.PAGE_NUMBER) int pageNumber,
            @RequestParam(defaultValue = AppConstants.PAGE_SIZE) int pageSize,
            @RequestParam(defaultValue = AppConstants.SORT_PRODUCTS_BY) String sortBy,
            @RequestParam(defaultValue = AppConstants.SORT_DIR) String sortOrder) {
        User user = authUtil.loggedInUser();
        return ResponseEntity.ok(productService.getSellerProducts(user, pageNumber, pageSize, sortBy, sortOrder));
    }

    @PutMapping({"/admin/products/{productId}", "/seller/products/{productId}"})
    public ResponseEntity<ProductResponse> updateProduct(@PathVariable Long productId,
                                                         @Valid @RequestBody ProductRequest request) {
        User user = authUtil.loggedInUser();
        return ResponseEntity.ok(productService.updateProduct(productId, request, user));
    }

    @PutMapping(value = {"/admin/products/{productId}/image", "/seller/products/{productId}/image"},
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ProductResponse> updateProductImage(@PathVariable Long productId,
                                                              @RequestParam("image") MultipartFile image) {
        User user = authUtil.loggedInUser();
        return ResponseEntity.ok(productService.updateProductImage(productId, image, user));
    }

    @DeleteMapping({"/admin/products/{productId}", "/seller/products/{productId}"})
    public ResponseEntity<String> deleteProduct(@PathVariable Long productId) {
        User user = authUtil.loggedInUser();
        return ResponseEntity.ok(productService.deleteProduct(productId, user));
    }
}
