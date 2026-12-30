package com.ecommerce;

import com.ecommerce.dto.RazorpayPaymentResponse;
import com.ecommerce.service.RazorpayService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:delivery;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class DeliveryFlowTest {

    private static final String KEY_SECRET = "test-razorpay-key-secret";
    private static final String WEBHOOK_SECRET = "test-razorpay-webhook-secret";
    private static final long PAISE = 2000;

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @MockitoSpyBean
    private RazorpayService razorpayService;

    private String admin;
    private String customer;
    private Integer productId;
    private Integer addressId;

    @BeforeEach
    void setUp() throws Exception {
        String unique = UUID.randomUUID().toString().substring(0, 8);
        admin = login("admin@example.com", "test-password");
        customer = register("john" + unique);
        Integer categoryId = read(send(post("/admin/categories"), admin, """
                {"categoryName": "Books %s"}""".formatted(unique)).andExpect(status().isCreated()), "$.categoryId");
        productId = read(send(post("/admin/products"), admin, """
                {"categoryId": %d, "productName": "Novel", "description": "A long story",
                 "quantity": 50, "price": 20.00, "discount": 0}""".formatted(categoryId))
                .andExpect(status().isCreated()), "$.productId");
        addressId = address("22.5726", "88.3639");
        doAnswer(call -> "order_" + UUID.randomUUID().toString().substring(0, 14))
                .when(razorpayService).createOrder(anyLong(), anyString(), anyString());
    }

    @Test
    void aCapturedPaymentCreatesExactlyOneAvailableDelivery() throws Exception {
        Integer orderId = order("UPI");
        String razorpayOrderId = razorpayOrder(orderId);
        assertThat(deliveries(orderId)).isEmpty();
        gatewayReturns("pay_1", razorpayOrderId, "captured", PAISE);

        verifyPayment(orderId, razorpayOrderId, "pay_1").andExpect(status().isOk());
        webhook("payment.captured", "pay_1", razorpayOrderId, PAISE);
        webhook("payment.captured", "pay_1", razorpayOrderId, PAISE);

        assertThat(deliveries(orderId)).containsExactly("AVAILABLE");
    }

    @Test
    void ordersWithoutACapturedPaymentGetNoDelivery() throws Exception {
        Integer cashOrder = order("CASH_ON_DELIVERY");
        Integer orderId = order("CARD");
        String razorpayOrderId = razorpayOrder(orderId);
        gatewayReturns("pay_1", razorpayOrderId, "authorized", PAISE);

        verifyPayment(orderId, razorpayOrderId, "pay_1").andExpect(status().isOk());
        webhook("payment.captured", "pay_1", razorpayOrderId, 100);
        webhook("payment.failed", "pay_1", razorpayOrderId, PAISE);

        assertThat(deliveries(cashOrder)).isEmpty();
        assertThat(deliveries(orderId)).isEmpty();
    }

    @Test
    void aPaymentCapturedAfterCancellationCreatesNoDelivery() throws Exception {
        Integer orderId = order("CARD");
        String razorpayOrderId = razorpayOrder(orderId);
        setOrderStatus(orderId, "CANCELLED");

        webhook("payment.captured", "pay_1", razorpayOrderId, PAISE);

        assertThat(deliveries(orderId)).isEmpty();
    }

    @Test
    void cancellingAnOrderCancelsItsDelivery() throws Exception {
        Integer orderId = paidOrder();

        setOrderStatus(orderId, "CANCELLED");

        assertThat(deliveries(orderId)).containsExactly("CANCELLED");
    }

    @Test
    void markingAnUnassignedOrderDeliveredByHandClosesItsDelivery() throws Exception {
        Integer orderId = paidOrder();

        setOrderStatus(orderId, "DELIVERED");

        assertThat(deliveries(orderId)).containsExactly("CANCELLED");
    }

    private List<String> deliveries(Integer orderId) {
        return jdbcTemplate.queryForList("select status from deliveries where order_id = ?", String.class, orderId);
    }

    private Integer address(String latitude, String longitude) throws Exception {
        return read(send(post("/addresses"), customer, """
                {"street": "Main Street", "buildingName": "Tower One", "city": "Kolkata",
                 "state": "West Bengal", "country": "India", "pincode": "700001",
                 "latitude": %s, "longitude": %s}""".formatted(latitude, longitude))
                .andExpect(status().isCreated()), "$.addressId");
    }

    private Integer order(String method) throws Exception {
        send(post("/cart/items"), customer, """
                {"productId": %d, "quantity": 1}""".formatted(productId))
                .andExpect(status().isCreated());
        return read(send(post("/orders"), customer, """
                {"addressId": %d, "paymentMethod": "%s"}""".formatted(addressId, method))
                .andExpect(status().isCreated()), "$.orderId");
    }

    private Integer paidOrder() throws Exception {
        Integer orderId = order("CARD");
        webhook("payment.captured", "pay_1", razorpayOrder(orderId), PAISE);
        return orderId;
    }

    private String razorpayOrder(Integer orderId) throws Exception {
        return read(send(post("/orders/{orderId}/payment", orderId), customer, null)
                .andExpect(status().isOk()), "$.razorpayOrderId");
    }

    private ResultActions verifyPayment(Integer orderId, String razorpayOrderId, String paymentId)
            throws Exception {
        return send(post("/orders/{orderId}/payment/verify", orderId), customer, """
                {"razorpayOrderId": "%s", "razorpayPaymentId": "%s", "razorpaySignature": "%s"}"""
                .formatted(razorpayOrderId, paymentId, sign(razorpayOrderId + "|" + paymentId, KEY_SECRET)));
    }

    private void gatewayReturns(String paymentId, String razorpayOrderId, String paymentStatus, long amount) {
        doReturn(new RazorpayPaymentResponse(paymentId, razorpayOrderId, paymentStatus, amount, "INR", null))
                .when(razorpayService).fetchPayment(paymentId);
    }

    private void webhook(String event, String paymentId, String razorpayOrderId, long amount) throws Exception {
        String body = """
                {"event": "%s", "payload": {"payment": {"entity": {"id": "%s", "order_id": "%s",
                 "status": "%s", "amount": %d, "currency": "INR"}}}}"""
                .formatted(event, paymentId, razorpayOrderId, event.substring(event.indexOf('.') + 1), amount);
        send(post("/webhooks/razorpay").header("X-Razorpay-Signature", sign(body, WEBHOOK_SECRET)), null, body)
                .andExpect(status().isOk());
    }

    private static String sign(String payload, String secret) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
    }

    private void setOrderStatus(Integer orderId, String next) throws Exception {
        send(put("/admin/orders/{orderId}/status", orderId), admin, """
                {"status": "%s"}""".formatted(next)).andExpect(status().isOk());
    }

    private String register(String name) throws Exception {
        send(post("/auth/register"), null, """
                {"userName": "%s", "email": "%s@example.com", "password": "password123"}""".formatted(name, name))
                .andExpect(status().isCreated());
        return login(name + "@example.com", "password123");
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
