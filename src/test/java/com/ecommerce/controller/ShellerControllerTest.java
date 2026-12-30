package com.ecommerce.controller;

import com.ecommerce.dto.ImageUploadResponse;
import com.ecommerce.exception.ImageUploadException;
import com.ecommerce.service.FileService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:seller;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class ShellerControllerTest {

    private static final String FIRST_URL = "https://ik.imagekit.io/test/first.png";
    private static final String SECOND_URL = "https://ik.imagekit.io/test/second.png";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FileService fileService;

    private String admin;
    private String seller;

    @BeforeEach
    void setUp() throws Exception {
        admin = login("admin@example.com", "test-password");
        seller = login("seller@example.com", "test-password");
        when(fileService.uploadImage(any(), eq("/products")))
                .thenReturn(new ImageUploadResponse(FIRST_URL, "first-file"),
                        new ImageUploadResponse(SECOND_URL, "second-file"));
    }

    @Test
    void aSellerCanFetchCategoriesToPickFrom() throws Exception {
        createCategory("Gardening");

        send(get("/seller/categories?pageSize=100"), seller)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.categoryName == 'Gardening')]").exists());
    }

    @Test
    void aSellerCanAddViewAndDeleteAProductWithAnImage() throws Exception {
        Integer categoryId = createCategory("Kitchen");

        Integer productId = read(send(form(HttpMethod.POST, "/seller/products", categoryId, "Kettle")
                .file(image()), seller)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.image").value(FIRST_URL))
                .andExpect(jsonPath("$.specialPrice").value(18.00)), "$.productId");
        send(get("/seller/products/{productId}", productId), seller)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productName").value("Kettle"))
                .andExpect(jsonPath("$.image").value(FIRST_URL));
        send(get("/seller/products?pageSize=100"), seller)
                .andExpect(jsonPath("$.content[?(@.productName == 'Kettle')]").exists());

        send(delete("/seller/products/{productId}", productId), seller)
                .andExpect(status().isOk());
        send(get("/seller/products/{productId}", productId), seller)
                .andExpect(status().isNotFound());
        verify(fileService).deleteImage("first-file");
    }

    @Test
    void updatingWithANewImageReplacesTheOldOne() throws Exception {
        Integer categoryId = createCategory("Lighting");
        Integer productId = createProduct(categoryId, "Lamp");

        send(form(HttpMethod.PUT, "/seller/products/" + productId, categoryId, "Desk Lamp").file(image()), seller)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productName").value("Desk Lamp"))
                .andExpect(jsonPath("$.image").value(SECOND_URL));

        verify(fileService).deleteImage("first-file");
    }

    @Test
    void updatingWithoutAnImageKeepsTheCurrentOne() throws Exception {
        Integer categoryId = createCategory("Stationery");
        Integer productId = createProduct(categoryId, "Pencil");

        send(form(HttpMethod.PUT, "/seller/products/" + productId, categoryId, "Pencil Set"), seller)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productName").value("Pencil Set"))
                .andExpect(jsonPath("$.image").value(FIRST_URL));
        send(form(HttpMethod.PUT, "/seller/products/" + productId, categoryId, "Pencil Box")
                .file(new MockMultipartFile("image", "", "application/octet-stream", new byte[0])), seller)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.image").value(FIRST_URL));

        verify(fileService, never()).deleteImage(anyString());
    }

    @Test
    void aSellerCanReplaceOnlyTheImage() throws Exception {
        Integer categoryId = createCategory("Decor");
        Integer productId = createProduct(categoryId, "Vase");

        send(multipart(HttpMethod.PUT, "/seller/products/{productId}/image", productId).file(image()), seller)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productName").value("Vase"))
                .andExpect(jsonPath("$.image").value(SECOND_URL));

        verify(fileService).deleteImage("first-file");
    }

    @Test
    void aProductNeedsAnImageToBeAdded() throws Exception {
        Integer categoryId = createCategory("Footwear");

        send(form(HttpMethod.POST, "/seller/products", categoryId, "Sandal"), seller)
                .andExpect(status().isBadRequest());

        verifyNoInteractions(fileService);
    }

    @Test
    void invalidFieldsAreReportedByName() throws Exception {
        Integer categoryId = createCategory("Clothing");

        send(form(HttpMethod.POST, "/seller/products", categoryId, "ab").file(image()), seller)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.productName").exists());

        verifyNoInteractions(fileService);
    }

    @Test
    void aFailedUploadDoesNotSaveTheProductOrItsChanges() throws Exception {
        Integer categoryId = createCategory("Furniture");
        Integer productId = createProduct(categoryId, "Chair");
        when(fileService.uploadImage(any(), eq("/products")))
                .thenThrow(new ImageUploadException("a.png", "the image service is unavailable"));

        send(form(HttpMethod.POST, "/seller/products", categoryId, "Table").file(image()), seller)
                .andExpect(status().isBadGateway());
        send(form(HttpMethod.PUT, "/seller/products/" + productId, categoryId, "Stool").file(image()), seller)
                .andExpect(status().isBadGateway());

        send(get("/seller/products?pageSize=100"), seller)
                .andExpect(jsonPath("$.content[?(@.productName == 'Table')]").doesNotExist());
        send(get("/seller/products/{productId}", productId), seller)
                .andExpect(jsonPath("$.productName").value("Chair"));
    }

    @Test
    void aSellerCannotViewOrChangeSomeoneElsesProduct() throws Exception {
        Integer categoryId = createCategory("Outdoors");
        Integer productId = read(send(post("/admin/products").contentType(MediaType.APPLICATION_JSON).content("""
                {"categoryId": %d, "productName": "Tent", "description": "A long story",
                 "quantity": 5, "price": 20.00, "discount": 10}""".formatted(categoryId)), admin)
                .andExpect(status().isCreated()), "$.productId");

        send(get("/seller/products/{productId}", productId), seller)
                .andExpect(status().isForbidden());
        send(form(HttpMethod.PUT, "/seller/products/" + productId, categoryId, "Mine now").file(image()), seller)
                .andExpect(status().isForbidden());
        send(delete("/seller/products/{productId}", productId), seller)
                .andExpect(status().isForbidden());

        verifyNoInteractions(fileService);
    }

    @Test
    void aCustomerCannotUseSellerUrls() throws Exception {
        send(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"userName": "jane", "email": "jane@example.com", "password": "password123"}"""), null)
                .andExpect(status().isCreated());
        String customer = login("jane@example.com", "password123");

        send(get("/seller/categories"), customer).andExpect(status().isForbidden());
        send(get("/seller/products/1"), customer).andExpect(status().isForbidden());
        send(get("/seller/orders"), customer).andExpect(status().isForbidden());
        send(put("/seller/orders/20/status").contentType(MediaType.APPLICATION_JSON).content("""
                {"status": "DELIVERED"}"""), customer)
                .andExpect(status().isForbidden());
    }

    private Integer createCategory(String name) throws Exception {
        return read(send(post("/admin/categories").contentType(MediaType.APPLICATION_JSON)
                .content("{\"categoryName\": \"%s\"}".formatted(name)), admin)
                .andExpect(status().isCreated()), "$.categoryId");
    }

    private Integer createProduct(Integer categoryId, String name) throws Exception {
        return read(send(form(HttpMethod.POST, "/seller/products", categoryId, name).file(image()), seller)
                .andExpect(status().isCreated()), "$.productId");
    }

    private MockMultipartHttpServletRequestBuilder form(HttpMethod method, String url, Integer categoryId,
                                                        String name) {
        MockMultipartHttpServletRequestBuilder request = multipart(method, url);
        request.param("categoryId", categoryId.toString())
                .param("productName", name)
                .param("description", "A long story")
                .param("quantity", "5")
                .param("price", "20.00")
                .param("discount", "10");
        return request;
    }

    private MockMultipartFile image() {
        return new MockMultipartFile("image", "a.png", "image/png", new byte[]{1});
    }

    private String login(String email, String password) throws Exception {
        return read(send(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, password)), null)
                .andExpect(status().isOk()), "$.accessToken");
    }

    private ResultActions send(AbstractMockHttpServletRequestBuilder<?> request, String token) throws Exception {
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        return mockMvc.perform(request);
    }

    private <T> T read(ResultActions result, String path) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), path);
    }
}
