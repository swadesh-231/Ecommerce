package com.ecommerce;

import com.ecommerce.dto.RazorpayPaymentResponse;
import com.ecommerce.service.RazorpayService;
import com.ecommerce.service.UnpaidOrderScheduler;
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
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:payments;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class PaymentFlowTest {

    private static final String KEY_SECRET = "test-razorpay-key-secret";
    private static final String WEBHOOK_SECRET = "test-razorpay-webhook-secret";
    private static final long PAISE = 4000;

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private UnpaidOrderScheduler unpaidOrderScheduler;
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
                 "quantity": 5, "price": 20.00, "discount": 0}""".formatted(categoryId))
                .andExpect(status().isCreated()), "$.productId");
        addressId = read(send(post("/addresses"), customer, """
                {"street": "Main Street", "buildingName": "Tower One", "city": "Kolkata",
                 "state": "West Bengal", "country": "India", "pincode": "700001"}""")
                .andExpect(status().isCreated()), "$.addressId");
        doAnswer(call -> "order_" + UUID.randomUUID().toString().substring(0, 14))
                .when(razorpayService).createOrder(anyLong(), anyString(), anyString());
    }

    @Test
    void anOnlineOrderWaitsForPaymentAndIsConfirmedOnceVerified() throws Exception {
        addToCart();
        Integer orderId = read(placeOrder("UPI")
                .andExpect(jsonPath("$.orderStatus").value("PENDING"))
                .andExpect(jsonPath("$.payment.paymentStatus").value("PENDING")), "$.orderId");
        assertStock(3);

        String razorpayOrderId = read(startPayment(orderId, customer)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keyId").value("rzp_test_key"))
                .andExpect(jsonPath("$.amount").value((int) PAISE))
                .andExpect(jsonPath("$.currency").value("INR")), "$.razorpayOrderId");
        gatewayReturns("pay_1", razorpayOrderId, "captured", PAISE);

        verifyPayment(orderId, customer, razorpayOrderId, "pay_1")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderStatus").value("ACCEPTED"))
                .andExpect(jsonPath("$.payment.paymentStatus").value("SUCCESS"))
                .andExpect(jsonPath("$.payment.pgPaymentId").value("pay_1"))
                .andExpect(jsonPath("$.payment.pgName").value("RAZORPAY"));
        verifyPayment(orderId, customer, razorpayOrderId, "pay_1")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderStatus").value("ACCEPTED"));
        startPayment(orderId, customer).andExpect(status().isConflict());
    }

    @Test
    void retryingReturnsTheSameRazorpayOrder() throws Exception {
        Integer orderId = onlineOrder();

        String first = razorpayOrder(orderId);
        String second = razorpayOrder(orderId);

        assertThat(second).isEqualTo(first);
        verify(razorpayService, times(1)).createOrder(anyLong(), anyString(), anyString());
    }

    @Test
    void aForgedSignatureChangesNothing() throws Exception {
        Integer orderId = onlineOrder();
        String razorpayOrderId = razorpayOrder(orderId);

        send(post("/orders/{orderId}/payment/verify", orderId), customer, """
                {"razorpayOrderId": "%s", "razorpayPaymentId": "pay_1", "razorpaySignature": "forged"}"""
                .formatted(razorpayOrderId))
                .andExpect(status().isPaymentRequired());

        assertOrder(orderId, "PENDING", "PENDING");
    }

    @Test
    void aSignatureFromAnotherOrderCannotBeReused() throws Exception {
        Integer paidOrder = onlineOrder();
        String paidRazorpayOrder = razorpayOrder(paidOrder);
        addToCart();
        Integer otherOrder = read(placeOrder("CARD"), "$.orderId");
        razorpayOrder(otherOrder);
        gatewayReturns("pay_1", paidRazorpayOrder, "captured", PAISE);

        verifyPayment(otherOrder, customer, paidRazorpayOrder, "pay_1").andExpect(status().isPaymentRequired());

        assertOrder(otherOrder, "PENDING", "PENDING");
    }

    @Test
    void aPaymentForTheWrongAmountIsNotAccepted() throws Exception {
        Integer orderId = onlineOrder();
        String razorpayOrderId = razorpayOrder(orderId);
        gatewayReturns("pay_1", razorpayOrderId, "captured", 100);

        verifyPayment(orderId, customer, razorpayOrderId, "pay_1").andExpect(status().isPaymentRequired());
        webhook("payment.captured", "pay_1", razorpayOrderId, 100).andExpect(status().isOk());

        assertOrder(orderId, "PENDING", "PENDING");
    }

    @Test
    void anAuthorizedPaymentStaysPendingUntilCaptured() throws Exception {
        Integer orderId = onlineOrder();
        String razorpayOrderId = razorpayOrder(orderId);
        gatewayReturns("pay_1", razorpayOrderId, "authorized", PAISE);

        verifyPayment(orderId, customer, razorpayOrderId, "pay_1")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderStatus").value("PENDING"));
    }

    @Test
    void onlyTheOwnerCanPayForAnOrder() throws Exception {
        Integer orderId = onlineOrder();
        String razorpayOrderId = razorpayOrder(orderId);
        String stranger = register("eve" + UUID.randomUUID().toString().substring(0, 8));

        startPayment(orderId, stranger).andExpect(status().isForbidden());
        verifyPayment(orderId, stranger, razorpayOrderId, "pay_1").andExpect(status().isForbidden());
        startPayment(orderId, null).andExpect(status().isUnauthorized());
    }

    @Test
    void aCashOrderCannotBePaidOnline() throws Exception {
        addToCart();
        Integer orderId = read(placeOrder("CASH_ON_DELIVERY")
                .andExpect(jsonPath("$.orderStatus").value("ACCEPTED")), "$.orderId");

        startPayment(orderId, customer).andExpect(status().isBadRequest());
    }

    @Test
    void anUnpaidOrderCannotBeMovedForwardByHand() throws Exception {
        Integer orderId = onlineOrder();

        for (String next : new String[]{"ACCEPTED", "SHIPPED", "DELIVERED"}) {
            setStatus(orderId, next).andExpect(status().isConflict());
        }

        assertOrder(orderId, "PENDING", "PENDING");
    }

    @Test
    void theCapturedWebhookConfirmsTheOrderOnlyOnce() throws Exception {
        Integer orderId = onlineOrder();
        String razorpayOrderId = razorpayOrder(orderId);

        webhook("payment.captured", "pay_1", razorpayOrderId, PAISE).andExpect(status().isOk());
        setStatus(orderId, "SHIPPED").andExpect(status().isOk());
        webhook("payment.captured", "pay_1", razorpayOrderId, PAISE).andExpect(status().isOk());

        assertOrder(orderId, "SHIPPED", "SUCCESS");
    }

    @Test
    void aFailedPaymentCanStillSucceedLater() throws Exception {
        Integer orderId = onlineOrder();
        String razorpayOrderId = razorpayOrder(orderId);

        webhook("payment.failed", "pay_1", razorpayOrderId, PAISE).andExpect(status().isOk());
        assertOrder(orderId, "PENDING", "FAILED");
        assertThat(razorpayOrder(orderId)).isEqualTo(razorpayOrderId);
        webhook("payment.captured", "pay_2", razorpayOrderId, PAISE).andExpect(status().isOk());

        assertOrder(orderId, "ACCEPTED", "SUCCESS");
    }

    @Test
    void aLateFailureDoesNotUndoASuccess() throws Exception {
        Integer orderId = onlineOrder();
        String razorpayOrderId = razorpayOrder(orderId);

        webhook("payment.captured", "pay_2", razorpayOrderId, PAISE).andExpect(status().isOk());
        webhook("payment.failed", "pay_1", razorpayOrderId, PAISE).andExpect(status().isOk());

        assertOrder(orderId, "ACCEPTED", "SUCCESS");
    }

    @Test
    void moneyForACancelledOrderIsRecordedWithoutRevivingIt() throws Exception {
        Integer orderId = onlineOrder();
        String razorpayOrderId = razorpayOrder(orderId);
        setStatus(orderId, "CANCELLED").andExpect(status().isOk());

        webhook("payment.captured", "pay_1", razorpayOrderId, PAISE).andExpect(status().isOk());

        assertOrder(orderId, "CANCELLED", "SUCCESS");
        assertStock(5);
    }

    @Test
    void anOrderCancelledWhileVerifyingStaysCancelled() throws Exception {
        Integer orderId = onlineOrder();
        String razorpayOrderId = razorpayOrder(orderId);
        doAnswer(call -> {
            CompletableFuture.runAsync(() -> {
                try {
                    setStatus(orderId, "CANCELLED").andExpect(status().isOk());
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }).join();
            return new RazorpayPaymentResponse("pay_1", razorpayOrderId, "captured", PAISE, "INR", null);
        }).when(razorpayService).fetchPayment("pay_1");

        verifyPayment(orderId, customer, razorpayOrderId, "pay_1").andExpect(status().isOk());

        assertOrder(orderId, "CANCELLED", "SUCCESS");
    }

    @Test
    void cancellingAPaidOrderKeepsThePaymentOnRecord() throws Exception {
        Integer orderId = onlineOrder();
        webhook("payment.captured", "pay_1", razorpayOrder(orderId), PAISE).andExpect(status().isOk());

        setStatus(orderId, "CANCELLED").andExpect(status().isOk());

        assertOrder(orderId, "CANCELLED", "SUCCESS");
    }

    @Test
    void anUnsignedOrForgedWebhookIsRejected() throws Exception {
        Integer orderId = onlineOrder();
        String body = event("payment.captured", "pay_1", razorpayOrder(orderId), PAISE);

        send(post("/webhooks/razorpay"), null, body).andExpect(status().isBadRequest());
        send(post("/webhooks/razorpay").header("X-Razorpay-Signature", sign(body, KEY_SECRET)), null, body)
                .andExpect(status().isBadRequest());

        assertOrder(orderId, "PENDING", "PENDING");
    }

    @Test
    void webhooksAboutOtherThingsAreAcknowledged() throws Exception {
        webhook("payment.captured", "pay_1", "order_unknown", PAISE).andExpect(status().isOk());
        webhook("refund.created", "pay_1", "order_unknown", PAISE).andExpect(status().isOk());
    }

    @Test
    void anOrderUnpaidForFifteenMinutesIsCancelledAndRestocked() throws Exception {
        Integer staleOrder = onlineOrder();
        addToCart();
        Integer freshOrder = read(placeOrder("CARD").andExpect(status().isCreated()), "$.orderId");
        assertStock(1);
        backdate(staleOrder, 16);
        backdate(freshOrder, 14);

        unpaidOrderScheduler.cancelUnpaidOrders();
        unpaidOrderScheduler.cancelUnpaidOrders();

        assertOrder(staleOrder, "CANCELLED", "FAILED");
        assertOrder(freshOrder, "PENDING", "PENDING");
        assertStock(3);
    }

    private Integer onlineOrder() throws Exception {
        addToCart();
        return read(placeOrder("CARD").andExpect(status().isCreated()), "$.orderId");
    }

    private void addToCart() throws Exception {
        send(post("/cart/items"), customer, """
                {"productId": %d, "quantity": 2}""".formatted(productId))
                .andExpect(status().isCreated());
    }

    private ResultActions placeOrder(String method) throws Exception {
        return send(post("/orders"), customer, """
                {"addressId": %d, "paymentMethod": "%s"}""".formatted(addressId, method));
    }

    private ResultActions startPayment(Integer orderId, String token) throws Exception {
        return send(post("/orders/{orderId}/payment", orderId), token, null);
    }

    private String razorpayOrder(Integer orderId) throws Exception {
        return read(startPayment(orderId, customer).andExpect(status().isOk()), "$.razorpayOrderId");
    }

    private ResultActions verifyPayment(Integer orderId, String token, String razorpayOrderId, String paymentId)
            throws Exception {
        return send(post("/orders/{orderId}/payment/verify", orderId), token, """
                {"razorpayOrderId": "%s", "razorpayPaymentId": "%s", "razorpaySignature": "%s"}"""
                .formatted(razorpayOrderId, paymentId, sign(razorpayOrderId + "|" + paymentId, KEY_SECRET)));
    }

    private void gatewayReturns(String paymentId, String razorpayOrderId, String paymentStatus, long amount) {
        doReturn(new RazorpayPaymentResponse(paymentId, razorpayOrderId, paymentStatus, amount, "INR", null))
                .when(razorpayService).fetchPayment(paymentId);
    }

    private ResultActions webhook(String event, String paymentId, String razorpayOrderId, long amount)
            throws Exception {
        String body = event(event, paymentId, razorpayOrderId, amount);
        return send(post("/webhooks/razorpay").header("X-Razorpay-Signature", sign(body, WEBHOOK_SECRET)),
                null, body);
    }

    private static String event(String event, String paymentId, String razorpayOrderId, long amount) {
        return """
                {"event": "%s", "payload": {"payment": {"entity": {"id": "%s", "order_id": "%s",
                 "status": "%s", "amount": %d, "currency": "INR", "error_description": "%s"}}}}"""
                .formatted(event, paymentId, razorpayOrderId, event.substring(event.indexOf('.') + 1), amount,
                        "Bank declined the payment ".repeat(20));
    }

    private static String sign(String payload, String secret) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
    }

    private ResultActions setStatus(Integer orderId, String next) throws Exception {
        return send(put("/admin/orders/{orderId}/status", orderId), admin, """
                {"status": "%s"}""".formatted(next));
    }

    private void assertOrder(Integer orderId, String orderStatus, String paymentStatus) throws Exception {
        send(get("/orders/{orderId}", orderId), customer, null)
                .andExpect(jsonPath("$.orderStatus").value(orderStatus))
                .andExpect(jsonPath("$.payment.paymentStatus").value(paymentStatus));
    }

    private void assertStock(int expected) throws Exception {
        send(get("/public/products/{productId}", productId), null, null)
                .andExpect(jsonPath("$.quantity").value(expected));
    }

    private void backdate(Integer orderId, int minutes) {
        jdbcTemplate.update("update orders set created_at = ? where order_id = ?",
                java.sql.Timestamp.from(Instant.now().minus(minutes, ChronoUnit.MINUTES)), orderId);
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
