package com.ecommerce;

import com.ecommerce.dto.ImageUploadResponse;
import com.ecommerce.service.FileService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:storefront;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class StorefrontApiTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FileService fileService;

    private String admin;
    private String seller;
    private Integer productId;

    @BeforeEach
    void setUp() throws Exception {
        admin = login("admin@example.com", "test-password");
        seller = login("seller@example.com", "test-password");
        Integer categoryId = read(send(post("/admin/categories"), admin, """
                {"categoryName": "Books %s"}""".formatted(unique())).andExpect(status().isCreated()), "$.categoryId");
        when(fileService.uploadImage(any(), eq("/products")))
                .thenReturn(new ImageUploadResponse("https://ik.imagekit.io/test/novel.png", "novel-file"));
        productId = read(mockMvc.perform(multipart("/seller/products")
                        .file(new MockMultipartFile("image", "a.png", "image/png", new byte[]{1}))
                        .param("categoryId", categoryId.toString())
                        .param("productName", "Novel")
                        .param("description", "A long story")
                        .param("quantity", "50")
                        .param("price", "20.00")
                        .param("discount", "10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + seller))
                .andExpect(status().isCreated()), "$.productId");
    }

    @Test
    void anyoneCanOpenASingleProduct() throws Exception {
        send(get("/public/products/{productId}", productId), null, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productId").value(productId))
                .andExpect(jsonPath("$.productName").value("Novel"))
                .andExpect(jsonPath("$.specialPrice").value(18.00));
    }

    @Test
    void openingAMissingProductIsNotFound() throws Exception {
        send(get("/public/products/{productId}", 999999), null, null)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.message").value("Product not found with productId: 999999"));
    }

    private static String unique() {
        return UUID.randomUUID().toString().substring(0, 8);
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
