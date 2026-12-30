package com.ecommerce;

import com.ecommerce.dto.RazorpayPaymentResponse;
import com.ecommerce.entity.User;
import com.ecommerce.entity.enums.Role;
import com.ecommerce.repository.UserRepository;
import com.ecommerce.service.RazorpayService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.Message;
import org.springframework.messaging.converter.SimpleMessageConverter;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.broker.SimpleBrokerMessageHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.lang.reflect.Type;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:delivery;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class DeliveryFlowTest {

    private static final String KEY_SECRET = "test-razorpay-key-secret";
    private static final String WEBHOOK_SECRET = "test-razorpay-webhook-secret";
    private static final long PAISE = 2000;
    private static final String TOPIC = "/topic/deliveries/available";

    @Value("${local.server.port}")
    private int port;
    @Autowired
    private SimpleBrokerMessageHandler broker;

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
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

    @Test
    void thePartnerAcceptsSeesTheAddressAndDeliversTheOrder() throws Exception {
        String partner = partner();
        Integer orderId = paidOrder();
        Integer deliveryId = deliveryOf(orderId);

        String available = body(send(get("/delivery-partner/deliveries/available?pageSize=100&sortOrder=desc"),
                partner, null).andExpect(status().isOk()));
        assertThat(JsonPath.<List<Integer>>read(available, "$.content[*].orderId")).contains(orderId);
        assertThat(available).doesNotContain("Main Street", "22.5726", "@example.com");

        send(post("/delivery-partner/deliveries/{id}/accept", deliveryId), partner, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
        send(get("/delivery-partner/deliveries/{id}", deliveryId), partner, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerName").isNotEmpty())
                .andExpect(jsonPath("$.address.street").value("Main Street"))
                .andExpect(jsonPath("$.address.latitude").value(22.5726))
                .andExpect(jsonPath("$.address.longitude").value(88.3639))
                .andExpect(jsonPath("$.navigationUrl")
                        .value("https://www.google.com/maps/dir/?api=1&destination=22.5726%2C88.3639"));
        String mine = body(send(get("/delivery-partner/deliveries?pageSize=100"), partner, null)
                .andExpect(status().isOk()));
        assertThat(JsonPath.<List<Integer>>read(mine, "$.content[*].deliveryId")).contains(deliveryId);

        advance(deliveryId, partner, "PICKED_UP").andExpect(status().isOk());
        assertOrderStatus(orderId, "SHIPPED");
        advance(deliveryId, partner, "OUT_FOR_DELIVERY").andExpect(status().isOk());
        advance(deliveryId, partner, "DELIVERED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deliveredAt").isNotEmpty());
        assertOrderStatus(orderId, "DELIVERED");
        send(get("/delivery-partner/deliveries/{id}", deliveryId), partner, null)
                .andExpect(status().isForbidden());
    }

    @Test
    void onlyOnePartnerWinsASimultaneousAccept() throws Exception {
        String first = partner();
        String second = secondPartner();

        for (int round = 0; round < 5; round++) {
            Integer deliveryId = deliveryOf(paidOrder());
            CountDownLatch start = new CountDownLatch(1);
            CompletableFuture<Integer> one = accept(deliveryId, first, start);
            CompletableFuture<Integer> two = accept(deliveryId, second, start);
            start.countDown();

            assertThat(List.of(one.join(), two.join())).containsExactlyInAnyOrder(200, 409);
        }
    }

    @Test
    void onlyTheAssignedPartnerCanSeeOrMoveADelivery() throws Exception {
        String assigned = partner();
        String other = secondPartner();
        Integer deliveryId = deliveryOf(paidOrder());

        send(get("/delivery-partner/deliveries/{id}", deliveryId), assigned, null)
                .andExpect(status().isForbidden());
        send(post("/delivery-partner/deliveries/{id}/accept", deliveryId), assigned, null)
                .andExpect(status().isOk());

        send(get("/delivery-partner/deliveries/{id}", deliveryId), other, null)
                .andExpect(status().isForbidden());
        advance(deliveryId, other, "PICKED_UP").andExpect(status().isForbidden());
        for (String outsider : new String[]{customer, admin}) {
            send(get("/delivery-partner/deliveries/available"), outsider, null).andExpect(status().isForbidden());
            send(get("/delivery-partner/deliveries/{id}", deliveryId), outsider, null)
                    .andExpect(status().isForbidden());
        }
        send(get("/delivery-partner/deliveries/available"), null, null).andExpect(status().isUnauthorized());
    }

    @Test
    void statusesMoveOneStepAtATimeAndNeverBackwards() throws Exception {
        String partner = partner();
        Integer deliveryId = deliveryOf(paidOrder());
        send(post("/delivery-partner/deliveries/{id}/accept", deliveryId), partner, null)
                .andExpect(status().isOk());

        for (String next : new String[]{"DELIVERED", "OUT_FOR_DELIVERY", "AVAILABLE", "CANCELLED", "ACCEPTED"}) {
            advance(deliveryId, partner, next).andExpect(status().isConflict());
        }
        advance(deliveryId, partner, "PICKED_UP").andExpect(status().isOk());
        advance(deliveryId, partner, "PICKED_UP").andExpect(status().isConflict());
    }

    @Test
    void aCancelledOrderCannotBeAcceptedOrAdvanced() throws Exception {
        String partner = partner();
        Integer unassigned = paidOrder();
        Integer assigned = paidOrder();
        send(post("/delivery-partner/deliveries/{id}/accept", deliveryOf(assigned)), partner, null)
                .andExpect(status().isOk());

        setOrderStatus(unassigned, "CANCELLED");
        setOrderStatus(assigned, "CANCELLED");

        send(post("/delivery-partner/deliveries/{id}/accept", deliveryOf(unassigned)), partner, null)
                .andExpect(status().isConflict());
        advance(deliveryOf(assigned), partner, "PICKED_UP").andExpect(status().isConflict());
        send(get("/delivery-partner/deliveries/{id}", deliveryOf(assigned)), partner, null)
                .andExpect(status().isForbidden());
    }

    @Test
    void markingAnAssignedOrderDeliveredByHandCompletesItsDelivery() throws Exception {
        String partner = partner();
        Integer orderId = paidOrder();
        send(post("/delivery-partner/deliveries/{id}/accept", deliveryOf(orderId)), partner, null)
                .andExpect(status().isOk());

        setOrderStatus(orderId, "DELIVERED");

        assertThat(deliveries(orderId)).containsExactly("DELIVERED");
    }

    @Test
    void anUnknownDeliveryIsNotFound() throws Exception {
        send(post("/delivery-partner/deliveries/{id}/accept", 999999), partner(), null)
                .andExpect(status().isNotFound());
    }

    @Test
    void partnersAreToldOnceWhenAPaymentIsCaptured() throws Exception {
        Listener listener = new Listener();
        StompSession session = connect(partner(), listener);
        session.subscribe(TOPIC, listener);
        awaitSubscriber();
        Integer orderId = order("CARD");
        String razorpayOrderId = razorpayOrder(orderId);
        assertThat(listener.messages.poll(500, TimeUnit.MILLISECONDS)).isNull();

        webhook("payment.captured", "pay_1", razorpayOrderId, PAISE);
        webhook("payment.captured", "pay_1", razorpayOrderId, PAISE);

        String message = listener.messages.poll(5, TimeUnit.SECONDS);
        assertThat(message).isNotNull();
        assertThat(JsonPath.<Integer>read(message, "$.orderId")).isEqualTo(orderId);
        assertThat(JsonPath.<String>read(message, "$.status")).isEqualTo("AVAILABLE");
        assertThat(message).doesNotContain("Main Street", "22.5726", "@example.com");
        assertThat(listener.messages.poll(500, TimeUnit.MILLISECONDS)).isNull();
        session.disconnect();
    }

    @Test
    void onlyADeliveryPartnerCanConnect() throws Exception {
        for (String token : new String[]{null, "rubbish", customer, admin}) {
            Listener listener = new Listener();
            CompletableFuture<StompSession> connecting = startConnecting(token, listener);

            assertThat(listener.errors.poll(5, TimeUnit.SECONDS)).isNotNull();
            assertThat(connecting.isDone() && !connecting.isCompletedExceptionally()).isFalse();
        }
    }

    @Test
    void aPartnerCannotSubscribeWithAWildcard() throws Exception {
        Listener listener = new Listener();
        StompSession session = connect(partner(), listener);

        session.subscribe("/topic/**", listener);

        assertThat(listener.errors.poll(5, TimeUnit.SECONDS)).isNotNull();
    }

    @Test
    void clientsCannotPublishMessages() throws Exception {
        Listener watcher = new Listener();
        StompSession watching = connect(partner(), watcher);
        watching.subscribe(TOPIC, watcher);
        awaitSubscriber();
        Listener sender = new Listener();
        StompSession sending = connect(secondPartner(), sender);

        sending.send(TOPIC, "{\"orderId\": 1}".getBytes(StandardCharsets.UTF_8));

        assertThat(sender.errors.poll(5, TimeUnit.SECONDS)).isNotNull();
        assertThat(watcher.messages.poll(500, TimeUnit.MILLISECONDS)).isNull();
        watching.disconnect();
    }

    @Test
    void skippingTheStompConnectDoesNotOpenTheTopic() throws Exception {
        for (String token : new String[]{null, customer}) {
            BlockingQueue<String> frames = new LinkedBlockingQueue<>();
            WebSocketHttpHeaders headers = new WebSocketHttpHeaders();
            if (token != null) {
                headers.setBearerAuth(token);
            }
            WebSocketSession socket = rawSocket(headers, frames);

            socket.sendMessage(new TextMessage("SUBSCRIBE\nid:0\ndestination:" + TOPIC + "\n\n\0"));

            assertThat(frames.poll(5, TimeUnit.SECONDS)).startsWith("ERROR");
        }
    }

    @Test
    void forgedFramesNeverReachPartners() throws Exception {
        Listener watcher = new Listener();
        StompSession watching = connect(partner(), watcher);
        watching.subscribe(TOPIC, watcher);
        awaitSubscriber();
        String connect = "CONNECT\naccept-version:1.2\nhost:localhost\nAuthorization:Bearer "
                + secondPartner() + "\n\n\0";

        for (String command : new String[]{"SEND", "MESSAGE"}) {
            for (boolean connected : new boolean[]{false, true}) {
                BlockingQueue<String> frames = new LinkedBlockingQueue<>();
                WebSocketSession socket = rawSocket(new WebSocketHttpHeaders(), frames);
                if (connected) {
                    socket.sendMessage(new TextMessage(connect));
                    assertThat(frames.poll(5, TimeUnit.SECONDS)).startsWith("CONNECTED");
                }

                socket.sendMessage(new TextMessage(command + "\ndestination:" + TOPIC
                        + "\ncontent-type:application/json\n\n{\"orderId\": 1}\0"));

                assertThat(watcher.messages.poll(500, TimeUnit.MILLISECONDS))
                        .as("%s frame, connected=%s", command, connected)
                        .isNull();
            }
        }
        watching.disconnect();
    }

    @Test
    void anotherSiteCannotOpenTheSocket() {
        WebSocketHttpHeaders headers = new WebSocketHttpHeaders();
        headers.setOrigin("http://evil.example.com");

        assertThatThrownBy(() -> new StandardWebSocketClient()
                .execute(new TextWebSocketHandler(), headers, socketUri()).get(5, TimeUnit.SECONDS))
                .isInstanceOf(ExecutionException.class);
    }

    private WebSocketSession rawSocket(WebSocketHttpHeaders headers, BlockingQueue<String> frames)
            throws Exception {
        return new StandardWebSocketClient().execute(new TextWebSocketHandler() {
            @Override
            protected void handleTextMessage(WebSocketSession session, TextMessage message) {
                frames.add(message.getPayload());
            }
        }, headers, socketUri()).get(5, TimeUnit.SECONDS);
    }

    private URI socketUri() {
        return URI.create("ws://localhost:" + port + "/api/v1/ws");
    }

    private CompletableFuture<StompSession> startConnecting(String token, Listener listener) {
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        client.setMessageConverter(new SimpleMessageConverter());
        StompHeaders headers = new StompHeaders();
        if (token != null) {
            headers.add(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        return client.connectAsync(socketUri(), new WebSocketHttpHeaders(), headers, listener);
    }

    private StompSession connect(String token, Listener listener) throws Exception {
        return startConnecting(token, listener).get(5, TimeUnit.SECONDS);
    }

    private void awaitSubscriber() throws InterruptedException {
        SimpMessageHeaderAccessor accessor = SimpMessageHeaderAccessor.create(SimpMessageType.MESSAGE);
        accessor.setDestination(TOPIC);
        Message<byte[]> probe = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
        for (int attempt = 0; attempt < 100; attempt++) {
            if (!broker.getSubscriptionRegistry().findSubscriptions(probe).isEmpty()) {
                return;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("No subscriber on " + TOPIC);
    }

    private static final class Listener extends StompSessionHandlerAdapter {
        private final BlockingQueue<String> messages = new LinkedBlockingQueue<>();
        private final BlockingQueue<String> errors = new LinkedBlockingQueue<>();

        @Override
        public Type getPayloadType(StompHeaders headers) {
            return byte[].class;
        }

        @Override
        public void handleFrame(StompHeaders headers, Object payload) {
            if (headers.getDestination() == null) {
                errors.add(String.valueOf(headers.getFirst("message")));
            } else {
                messages.add(new String((byte[]) payload, StandardCharsets.UTF_8));
            }
        }

        @Override
        public void handleTransportError(StompSession session, Throwable exception) {
            errors.add(String.valueOf(exception.getMessage()));
        }
    }

    private String partner() throws Exception {
        return login("delivery@example.com", "test-password");
    }

    private String secondPartner() throws Exception {
        String email = "second-partner@example.com";
        if (!userRepository.existsByEmail(email)) {
            userRepository.save(User.builder()
                    .userName("partner_two")
                    .email(email)
                    .password(passwordEncoder.encode("test-password"))
                    .roles(new HashSet<>(Set.of(Role.DELIVERY_PARTNER)))
                    .build());
        }
        return login(email, "test-password");
    }

    private Integer deliveryOf(Integer orderId) {
        return jdbcTemplate.queryForObject(
                "select delivery_id from deliveries where order_id = ?", Integer.class, orderId);
    }

    private CompletableFuture<Integer> accept(Integer deliveryId, String token, CountDownLatch start) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                start.await();
                return send(post("/delivery-partner/deliveries/{id}/accept", deliveryId), token, null)
                        .andReturn().getResponse().getStatus();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private ResultActions advance(Integer deliveryId, String token, String next) throws Exception {
        return send(put("/delivery-partner/deliveries/{id}/status", deliveryId), token, """
                {"status": "%s"}""".formatted(next));
    }

    private void assertOrderStatus(Integer orderId, String expected) throws Exception {
        send(get("/orders/{orderId}", orderId), customer, null)
                .andExpect(jsonPath("$.orderStatus").value(expected));
    }

    private String body(ResultActions result) throws Exception {
        return result.andReturn().getResponse().getContentAsString();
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
