package com.ecommerce.service.impl;

import com.ecommerce.dto.ImageUploadResponse;
import com.ecommerce.dto.PageResponse;
import com.ecommerce.dto.ProductRequest;
import com.ecommerce.dto.ProductResponse;
import com.ecommerce.entity.Cart;
import com.ecommerce.entity.CartItem;
import com.ecommerce.entity.Category;
import com.ecommerce.entity.Product;
import com.ecommerce.entity.User;
import com.ecommerce.entity.enums.Role;
import com.ecommerce.exception.ResourceAlreadyExistsException;
import com.ecommerce.exception.ResourceInUseException;
import com.ecommerce.exception.ResourceNotFoundException;
import com.ecommerce.exception.UnauthorizedActionException;
import com.ecommerce.lib.PageRequests;
import com.ecommerce.mapper.ProductMapper;
import com.ecommerce.repository.CartItemRepository;
import com.ecommerce.repository.CategoryRepository;
import com.ecommerce.repository.OrderItemRepository;
import com.ecommerce.repository.ProductRepository;
import com.ecommerce.service.FileService;
import com.ecommerce.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductServiceImpl implements ProductService {
    private static final Set<String> SORTABLE_FIELDS =
            Set.of("productId", "productName", "price", "specialPrice", "discount", "quantity");
    private static final String IMAGE_FOLDER = "/products";
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final CartItemRepository cartItemRepository;
    private final OrderItemRepository orderItemRepository;
    private final ProductMapper productMapper;
    private final FileService fileService;

    @Override
    @Transactional
    public ProductResponse createProduct(ProductRequest request, User seller) {
        Category category = findCategory(request.categoryId());
        if (productRepository.existsByCategoryAndProductNameIgnoreCase(category, request.productName())) {
            throw new ResourceAlreadyExistsException("Product", "productName", request.productName());
        }
        Product product = productMapper.toEntity(request);
        product.setCategory(category);
        product.setUser(seller);
        product.setSpecialPrice(specialPrice(request));
        return productMapper.toResponse(productRepository.save(product));
    }

    @Override
    public PageResponse<ProductResponse> getAllProducts(String keyword, String category, int pageNumber, int pageSize,
                                                        String sortBy, String sortOrder) {
        Specification<Product> specification = (root, query, cb) -> cb.conjunction();
        if (keyword != null && !keyword.isBlank()) {
            String pattern = "%" + escapeLike(keyword.strip().toLowerCase(Locale.ROOT)) + "%";
            specification = specification.and((root, query, cb) ->
                    cb.like(cb.lower(root.get("productName")), pattern, '\\'));
        }
        if (category != null && !category.isBlank()) {
            String categoryName = category.strip().toLowerCase(Locale.ROOT);
            specification = specification.and((root, query, cb) ->
                    cb.equal(cb.lower(root.get("category").get("categoryName")), categoryName));
        }
        return findPage(specification, pageRequest(pageNumber, pageSize, sortBy, sortOrder));
    }

    @Override
    public PageResponse<ProductResponse> getProductsByCategory(Long categoryId, int pageNumber, int pageSize,
                                                               String sortBy, String sortOrder) {
        Category category = findCategory(categoryId);
        return findPage((root, query, cb) -> cb.equal(root.get("category"), category),
                pageRequest(pageNumber, pageSize, sortBy, sortOrder));
    }

    @Override
    public PageResponse<ProductResponse> getSellerProducts(User seller, int pageNumber, int pageSize,
                                                           String sortBy, String sortOrder) {
        PageRequest pageRequest = pageRequest(pageNumber, pageSize, sortBy, sortOrder);
        return PageResponse.of(productRepository.findByUser(seller, pageRequest).map(productMapper::toResponse));
    }

    @Override
    public ProductResponse getProduct(Long productId, User user) {
        return productMapper.toResponse(findManageableProduct(productId, user, "view"));
    }

    @Override
    public ProductResponse getProductById(Long productId) {
        return productMapper.toResponse(findProduct(productId));
    }

    @Override
    @Transactional
    public ProductResponse updateProduct(Long productId, ProductRequest request, User user) {
        Product product = findManageableProduct(productId, user, "update");
        Category category = findCategory(request.categoryId());
        if (productRepository.existsByCategoryAndProductNameIgnoreCaseAndProductIdNot(
                category, request.productName(), productId)) {
            throw new ResourceAlreadyExistsException("Product", "productName", request.productName());
        }
        productMapper.updateEntity(request, product);
        product.setCategory(category);
        product.setSpecialPrice(specialPrice(request));
        repriceCartItems(product);
        return productMapper.toResponse(product);
    }

    @Override
    @Transactional
    public ProductResponse updateProductImage(Long productId, MultipartFile image, User user) {
        Product product = findManageableProduct(productId, user, "update");
        String previousFileId = product.getImageFileId();

        ImageUploadResponse uploaded = fileService.uploadImage(image, IMAGE_FOLDER);
        product.setImage(uploaded.url());
        product.setImageFileId(uploaded.fileId());
        productRepository.flush();

        if (previousFileId != null) {
            fileService.deleteImage(previousFileId);
        }
        return productMapper.toResponse(product);
    }

    @Override
    @Transactional
    public String deleteProduct(Long productId, User user) {
        Product product = findManageableProduct(productId, user, "delete");
        if (orderItemRepository.existsByProduct(product)) {
            throw new ResourceInUseException("Product", "productId", productId, "an order");
        }
        // the cart items themselves are removed by the cascade on Product.cartItems
        cartItemRepository.findByProduct(product).forEach(item ->
                item.getCart().setTotalPrice(item.getCart().getTotalPrice().subtract(lineTotal(item))));
        productRepository.delete(product);
        productRepository.flush();

        if (product.getImageFileId() != null) {
            fileService.deleteImage(product.getImageFileId());
        }
        return "Product deleted successfully with productId: " + productId;
    }

    private void repriceCartItems(Product product) {
        for (CartItem item : cartItemRepository.findByProduct(product)) {
            Cart cart = item.getCart();
            BigDecimal otherItems = cart.getTotalPrice().subtract(lineTotal(item));
            item.setProductPrice(product.getSpecialPrice());
            item.setDiscount(product.getDiscount());
            cart.setTotalPrice(otherItems.add(lineTotal(item)));
        }
    }

    private BigDecimal lineTotal(CartItem item) {
        return item.getProductPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
    }

    private BigDecimal specialPrice(ProductRequest request) {
        BigDecimal payablePercent = HUNDRED.subtract(request.discount());
        return request.price().multiply(payablePercent).divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    private PageRequest pageRequest(int pageNumber, int pageSize, String sortBy, String sortOrder) {
        return PageRequests.of(pageNumber, pageSize, sortBy, sortOrder, SORTABLE_FIELDS);
    }

    private PageResponse<ProductResponse> findPage(Specification<Product> specification, PageRequest pageRequest) {
        return PageResponse.of(productRepository.findAll(specification, pageRequest).map(productMapper::toResponse));
    }

    private String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private Category findCategory(Long categoryId) {
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category", "categoryId", categoryId));
    }

    private Product findProduct(Long productId) {
        return productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "productId", productId));
    }

    private Product findManageableProduct(Long productId, User user, String action) {
        Product product = findProduct(productId);
        if (!product.getUser().equals(user) && !user.getRoles().contains(Role.ADMIN)) {
            throw new UnauthorizedActionException(action, "product", productId);
        }
        return product;
    }
}
