package com.ecommerce;

import com.ecommerce.dto.ImageUploadResponse;
import com.ecommerce.service.FileService;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:flow;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class EcommerceFlowTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FileService fileService;

    @Test
    void aCustomerCanBuyAProductAndTheAdminSeesTheSale() throws Exception {
        String admin = login("admin@example.com", "test-password");
        String seller = login("seller@example.com", "test-password");
        send(post("/auth/register"), null, """
                {"userName": "john", "email": "john@example.com", "password": "password123"}""")
                .andExpect(status().isCreated());
        String customer = login("john@example.com", "password123");

        Integer categoryId = read(send(post("/admin/categories"), admin, """
                {"categoryName": "Books"}""").andExpect(status().isCreated()), "$.categoryId");
        when(fileService.uploadImage(any(), eq("/products")))
                .thenReturn(new ImageUploadResponse("https://ik.imagekit.io/test/novel.png", "novel-file"));
        Integer productId = read(mockMvc.perform(multipart("/seller/products")
                        .file(new MockMultipartFile("image", "a.png", "image/png", new byte[]{1}))
                        .param("categoryId", categoryId.toString())
                        .param("productName", "Novel")
                        .param("description", "A long story")
                        .param("quantity", "5")
                        .param("price", "20.00")
                        .param("discount", "10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + seller))
                .andExpect(status().isCreated()), "$.productId");
        send(get("/public/products"), null, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].specialPrice").value(18.00));

        Integer addressId = read(send(post("/addresses"), customer, """
                {"street": "Main Street", "buildingName": "Tower One", "city": "Kolkata",
                 "state": "West Bengal", "country": "India", "pincode": "700001"}""")
                .andExpect(status().isCreated()), "$.addressId");
        send(post("/cart/items"), customer, """
                {"productId": %d, "quantity": 2}""".formatted(productId))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalPrice").value(36.00));
        send(get("/cart"), customer, null)
                .andExpect(jsonPath("$.cartItems[0].product.productName").value("Novel"));

        Integer orderId = read(send(post("/orders"), customer, """
                {"addressId": %d, "paymentMethod": "CASH_ON_DELIVERY"}""".formatted(addressId))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderItems[0].product.quantity").value(3)), "$.orderId");
        send(get("/seller/orders"), seller, null)
                .andExpect(jsonPath("$.content[0].totalAmount").value(36.00));
        send(put("/seller/orders/{orderId}/status", orderId), seller, """
                {"status": "DELIVERED"}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payment.paymentStatus").value("SUCCESS"));
        send(get("/admin/orders"), admin, null)
                .andExpect(jsonPath("$.content[0].orderStatus").value("DELIVERED"));
        send(get("/admin/analytics"), admin, null)
                .andExpect(jsonPath("$.productCount").value(1))
                .andExpect(jsonPath("$.totalOrders").value(1))
                .andExpect(jsonPath("$.totalRevenue").value(36.00));
    }

    @Test
    void onlyTheHealthEndpointIsOpenWithoutAToken() throws Exception {
        send(get("/actuator/health"), null, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
        send(get("/actuator/info"), null, null)
                .andExpect(status().isUnauthorized());
    }

    @Test
    void theRefreshCookieRenewsTheSessionUntilLogout() throws Exception {
        send(post("/auth/register"), null, """
                {"userName": "jane", "email": "jane@example.com", "password": "password123"}""")
                .andExpect(status().isCreated());
        MockHttpServletResponse loggedIn = send(post("/auth/login"), null, """
                {"email": "jane@example.com", "password": "password123"}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andReturn().getResponse();
        Cookie refreshCookie = loggedIn.getCookie("refreshToken");
        assertThat(refreshCookie).isNotNull();
        assertThat(refreshCookie.getPath()).isEqualTo("/api/v1/auth");

        String renewed = read(send(post("/auth/refresh").cookie(refreshCookie), null, null)
                .andExpect(status().isOk()), "$.accessToken");
        send(get("/users/me"), renewed, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("jane@example.com"));
        send(get("/users/me"), refreshCookie.getValue(), null)
                .andExpect(status().isUnauthorized());

        Cookie cleared = send(post("/auth/logout"), renewed, null)
                .andExpect(status().isNoContent())
                .andReturn().getResponse().getCookie("refreshToken");
        assertThat(cleared).isNotNull();
        assertThat(cleared.getValue()).isEmpty();
        assertThat(cleared.getMaxAge()).isZero();
        send(post("/auth/refresh"), null, null)
                .andExpect(status().isUnauthorized());
    }

    private String login(String email, String password) throws Exception {
        return read(send(post("/auth/login"), null, """
                {"email": "%s", "password": "%s"}""".formatted(email, password))
                .andExpect(status().isOk()), "$.accessToken");
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String token, String body) throws Exception {
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request);
    }

    private <T> T read(ResultActions result, String path) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), path);
    }
}
