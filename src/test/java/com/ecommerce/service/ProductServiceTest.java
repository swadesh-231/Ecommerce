package com.ecommerce.service;

import com.ecommerce.dto.ImageUploadResponse;
import com.ecommerce.dto.ProductRequest;
import com.ecommerce.dto.ProductResponse;
import com.ecommerce.entity.Category;
import com.ecommerce.entity.Product;
import com.ecommerce.entity.User;
import com.ecommerce.entity.enums.Role;
import com.ecommerce.exception.InvalidRequestParameterException;
import com.ecommerce.exception.ResourceAlreadyExistsException;
import com.ecommerce.exception.ResourceInUseException;
import com.ecommerce.exception.UnauthorizedActionException;
import com.ecommerce.mapper.ProductMapperImpl;
import com.ecommerce.repository.CartItemRepository;
import com.ecommerce.repository.CategoryRepository;
import com.ecommerce.repository.OrderItemRepository;
import com.ecommerce.repository.ProductRepository;
import com.ecommerce.service.impl.ProductServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;
    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private CartItemRepository cartItemRepository;
    @Mock
    private OrderItemRepository orderItemRepository;
    @Mock
    private FileService fileService;

    private ProductService productService;

    private final User seller = user(1L, Role.SELLER);
    private final User otherSeller = user(2L, Role.SELLER);
    private final User admin = user(3L, Role.ADMIN);
    private final Category books = Category.builder().categoryId(5L).categoryName("Books").build();
    private final MockMultipartFile image = new MockMultipartFile("image", "a.png", "image/png", new byte[]{1});

    private final ProductRequest request = new ProductRequest(
            5L, "Novel", "A long story", 3, new BigDecimal("19.99"), new BigDecimal("15"));

    @BeforeEach
    void setUp() {
        productService = new ProductServiceImpl(productRepository, categoryRepository, cartItemRepository,
                orderItemRepository, new ProductMapperImpl(), fileService);
    }

    @Test
    void createProductAssignsTheSellerAndComputesTheSpecialPrice() {
        when(categoryRepository.findById(5L)).thenReturn(Optional.of(books));
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ProductResponse response = productService.createProduct(request, seller);

        assertThat(response.specialPrice()).isEqualTo(new BigDecimal("16.99"));
        assertThat(response.image()).isNull();
    }

    @Test
    void createProductRejectsADuplicateNameInTheCategory() {
        when(categoryRepository.findById(5L)).thenReturn(Optional.of(books));
        when(productRepository.existsByCategoryAndProductNameIgnoreCase(books, "Novel")).thenReturn(true);

        assertThatThrownBy(() -> productService.createProduct(request, seller))
                .isInstanceOf(ResourceAlreadyExistsException.class);
        verify(productRepository, never()).save(any(Product.class));
    }

    @Test
    void anotherSellerCannotChangeOrDeleteTheProduct() {
        when(productRepository.findById(10L)).thenReturn(Optional.of(product(null)));

        assertThatThrownBy(() -> productService.updateProduct(10L, request, otherSeller))
                .isInstanceOf(UnauthorizedActionException.class);
        assertThatThrownBy(() -> productService.updateProductImage(10L, image, otherSeller))
                .isInstanceOf(UnauthorizedActionException.class);
        assertThatThrownBy(() -> productService.deleteProduct(10L, otherSeller))
                .isInstanceOf(UnauthorizedActionException.class);
        verifyNoInteractions(fileService);
        verify(productRepository, never()).delete(any(Product.class));
    }

    @Test
    void anAdminCanDeleteAnySellersProduct() {
        Product product = product("old-file");
        when(productRepository.findById(10L)).thenReturn(Optional.of(product));

        productService.deleteProduct(10L, admin);

        verify(productRepository).delete(product);
        verify(fileService).deleteImage("old-file");
    }

    @Test
    void anOrderedProductCannotBeDeleted() {
        Product product = product("old-file");
        when(productRepository.findById(10L)).thenReturn(Optional.of(product));
        when(orderItemRepository.existsByProduct(product)).thenReturn(true);

        assertThatThrownBy(() -> productService.deleteProduct(10L, seller))
                .isInstanceOf(ResourceInUseException.class);
        verify(productRepository, never()).delete(any(Product.class));
        verifyNoInteractions(fileService);
    }

    @Test
    void updateProductImageSavesTheNewImageBeforeRemovingTheOldOne() {
        Product product = product("old-file");
        when(productRepository.findById(10L)).thenReturn(Optional.of(product));
        when(fileService.uploadImage(image, "/products"))
                .thenReturn(new ImageUploadResponse("https://ik.imagekit.io/test/new.png", "new-file"));

        ProductResponse response = productService.updateProductImage(10L, image, seller);

        assertThat(response.image()).isEqualTo("https://ik.imagekit.io/test/new.png");
        assertThat(product.getImageFileId()).isEqualTo("new-file");
        InOrder order = inOrder(productRepository, fileService);
        order.verify(productRepository).flush();
        order.verify(fileService).deleteImage("old-file");
    }

    @Test
    void listingRejectsAnUnknownSortField() {
        assertThatThrownBy(() -> productService.getAllProducts(null, null, 0, 10, "user.password", "asc"))
                .isInstanceOf(InvalidRequestParameterException.class);
        verifyNoInteractions(productRepository);
    }

    private Product product(String imageFileId) {
        return Product.builder().productId(10L).productName("Novel").description("A long story").quantity(3)
                .price(BigDecimal.TEN).specialPrice(BigDecimal.TEN).imageFileId(imageFileId)
                .category(books).user(seller).build();
    }

    private static User user(Long id, Role role) {
        User user = new User("user" + id, "user" + id + "@example.com", "encoded");
        user.setUserId(id);
        user.getRoles().add(role);
        return user;
    }
}
