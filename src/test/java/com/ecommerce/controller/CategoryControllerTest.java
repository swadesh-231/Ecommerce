package com.ecommerce.controller;

import com.ecommerce.dto.CategoryRequest;
import com.ecommerce.dto.CategoryResponse;
import com.ecommerce.dto.PageResponse;
import com.ecommerce.entity.User;
import com.ecommerce.entity.enums.Role;
import com.ecommerce.security.SecurityConfig;
import com.ecommerce.security.error.AuthEntryPointJwt;
import com.ecommerce.security.jwt.JwtService;
import com.ecommerce.security.user.CustomUserDetails;
import com.ecommerce.security.user.CustomUserDetailsService;
import com.ecommerce.service.CategoryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CategoryController.class)
@Import({SecurityConfig.class, AuthEntryPointJwt.class})
class CategoryControllerTest {

    private static final String BODY = """
            {"categoryName": "Books"}""";
    private static final CategoryRequest REQUEST = new CategoryRequest("Books");
    private static final CategoryResponse RESPONSE = new CategoryResponse(1L, "Books");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CategoryService categoryService;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    @Test
    void listingIsPublic() throws Exception {
        when(categoryService.getAllCategories(0, 10, "categoryId", "asc"))
                .thenReturn(new PageResponse<>(List.of(RESPONSE), 0, 10, 1, 1));

        mockMvc.perform(get("/public/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].categoryName").value("Books"));
    }

    @Test
    void writesWithoutATokenAreUnauthorized() throws Exception {
        mockMvc.perform(post("/admin/categories").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/admin/categories/1")).andExpect(status().isUnauthorized());
        verifyNoInteractions(categoryService);
    }

    @Test
    void writesAreForbiddenForACustomer() throws Exception {
        mockMvc.perform(post("/admin/categories").with(as(Role.CUSTOMER))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/admin/categories/1").with(as(Role.CUSTOMER)))
                .andExpect(status().isForbidden());
        verifyNoInteractions(categoryService);
    }

    @Test
    void createReturnsCreated() throws Exception {
        when(categoryService.createCategory(REQUEST)).thenReturn(RESPONSE);

        mockMvc.perform(post("/admin/categories").with(as(Role.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.categoryId").value(1));
    }

    @Test
    void createRejectsAShortName() throws Exception {
        mockMvc.perform(post("/admin/categories").with(as(Role.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"categoryName": "  ab    "}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.categoryName").exists());
        verifyNoInteractions(categoryService);
    }

    @Test
    void updateReturnsTheUpdatedCategory() throws Exception {
        when(categoryService.updateCategory(1L, REQUEST)).thenReturn(RESPONSE);

        mockMvc.perform(put("/admin/categories/1").with(as(Role.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryName").value("Books"));
    }

    @Test
    void deleteReturnsTheConfirmationMessage() throws Exception {
        when(categoryService.deleteCategory(1L)).thenReturn("Category deleted");

        mockMvc.perform(delete("/admin/categories/1").with(as(Role.ADMIN)))
                .andExpect(status().isOk())
                .andExpect(content().string("Category deleted"));
    }

    private static RequestPostProcessor as(Role role) {
        User loggedIn = new User("john", "john@example.com", "encoded");
        loggedIn.getRoles().add(role);
        return user(new CustomUserDetails(loggedIn));
    }
}
