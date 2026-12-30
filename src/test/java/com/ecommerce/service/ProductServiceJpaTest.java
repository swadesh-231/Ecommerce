package com.ecommerce.service;

import com.ecommerce.dto.PageResponse;
import com.ecommerce.dto.ProductRequest;
import com.ecommerce.dto.ProductResponse;
import com.ecommerce.entity.Address;
import com.ecommerce.entity.Cart;
import com.ecommerce.entity.CartItem;
import com.ecommerce.entity.Category;
import com.ecommerce.entity.Order;
import com.ecommerce.entity.OrderItem;
import com.ecommerce.entity.Product;
import com.ecommerce.entity.User;
import com.ecommerce.entity.enums.OrderStatus;
import com.ecommerce.entity.enums.Role;
import com.ecommerce.exception.ResourceInUseException;
import com.ecommerce.mapper.ProductMapperImpl;
import com.ecommerce.service.impl.ProductServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@Import({ProductServiceImpl.class, ProductMapperImpl.class})
class ProductServiceJpaTest {

    @Autowired
    private ProductService productService;
    @Autowired
    private TestEntityManager entityManager;
    @MockitoBean
    private FileService fileService;

    private User seller;
    private Category books;
    private Product novel;
    private Product atlas;
    private Cart cart;

    @BeforeEach
    void setUp() {
        seller = new User("seller", "seller@example.com", "encoded");
        seller.getRoles().add(Role.SELLER);
        entityManager.persist(seller);
        books = entityManager.persist(Category.builder().categoryName("Books").build());
        novel = persistProduct("Novel 100%", "10.00");
        atlas = persistProduct("Atlas", "30.00");

        User customer = entityManager.persist(new User("john", "john@example.com", "encoded"));
        cart = entityManager.persist(Cart.builder().user(customer).totalPrice(new BigDecimal("50.00")).build());
        persistCartItem(novel, 2);
        persistCartItem(atlas, 1);
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void updatingThePriceRepricesOnlyThatCartItem() {
        ProductRequest request = new ProductRequest(books.getCategoryId(), "Novel", "A long story", 3,
                new BigDecimal("20.00"), new BigDecimal("10"));

        productService.updateProduct(novel.getProductId(), request, seller);
        flushAndClear();

        // 2 x 18.00 for the novel, plus the untouched atlas at 30.00
        assertThat(entityManager.find(Cart.class, cart.getCartId()).getTotalPrice())
                .isEqualByComparingTo("66.00");
    }

    @Test
    void deletingAProductRemovesItFromCarts() {
        productService.deleteProduct(novel.getProductId(), seller);
        flushAndClear();

        Cart reloaded = entityManager.find(Cart.class, cart.getCartId());
        assertThat(reloaded.getTotalPrice()).isEqualByComparingTo("30.00");
        assertThat(reloaded.getCartItems()).hasSize(1);
        assertThat(entityManager.find(Product.class, novel.getProductId())).isNull();
    }

    @Test
    void anOrderedProductIsKept() {
        User customer = entityManager.persist(new User("jane", "jane@example.com", "encoded"));
        Address address = new Address("Main Street", "Tower One", "Kolkata", "West Bengal", "India", "700001");
        address.setUser(customer);
        entityManager.persist(address);
        Order order = new Order();
        order.setUser(customer);
        order.setEmail(customer.getEmail());
        order.setAddress(address);
        order.setOrderDate(LocalDate.now());
        order.setTotalAmount(BigDecimal.TEN);
        order.setOrderStatus(OrderStatus.ACCEPTED);
        entityManager.persist(order);
        entityManager.persist(OrderItem.builder().order(order).product(atlas).quantity(1)
                .orderedProductPrice(BigDecimal.TEN).build());
        flushAndClear();

        assertThatThrownBy(() -> productService.deleteProduct(atlas.getProductId(), seller))
                .isInstanceOf(ResourceInUseException.class);
    }

    @Test
    void searchFiltersByKeywordAndCategoryAndTreatsWildcardsLiterally() {
        PageResponse<ProductResponse> matches =
                productService.getAllProducts("100%", "books", 0, 10, "price", "desc");
        PageResponse<ProductResponse> none = productService.getAllProducts("_", null, 0, 10, "price", "desc");

        assertThat(matches.content()).extracting(ProductResponse::productName).containsExactly("Novel 100%");
        assertThat(none.content()).isEmpty();
    }

    @Test
    void listingByCategoryUsesTheRequestedOrder() {
        assertThat(productService.getProductsByCategory(books.getCategoryId(), 0, 10, "price", "desc").content())
                .extracting(ProductResponse::productName)
                .containsExactly("Atlas", "Novel 100%");
    }

    private Product persistProduct(String name, String price) {
        return entityManager.persist(Product.builder().productName(name).description("A long story").quantity(5)
                .price(new BigDecimal(price)).specialPrice(new BigDecimal(price))
                .category(books).user(seller).build());
    }

    private void persistCartItem(Product product, int quantity) {
        entityManager.persist(CartItem.builder().cart(cart).product(product).quantity(quantity)
                .productPrice(product.getSpecialPrice()).build());
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }
}
