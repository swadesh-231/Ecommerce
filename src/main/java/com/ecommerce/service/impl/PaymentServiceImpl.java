package com.ecommerce.service.impl;

import com.ecommerce.constants.AppConstants;
import com.ecommerce.dto.OrderResponse;
import com.ecommerce.dto.PaymentSummaryResponse;
import com.ecommerce.dto.PaymentVerificationRequest;
import com.ecommerce.dto.RazorpayOrderResponse;
import com.ecommerce.dto.RazorpayPaymentResponse;
import com.ecommerce.dto.RazorpayWebhookRequest;
import com.ecommerce.entity.Order;
import com.ecommerce.entity.Payment;
import com.ecommerce.entity.User;
import com.ecommerce.entity.enums.OrderStatus;
import com.ecommerce.entity.enums.PaymentMode;
import com.ecommerce.entity.enums.PaymentProvider;
import com.ecommerce.entity.enums.PaymentStatus;
import com.ecommerce.exception.InvalidWebhookSignatureException;
import com.ecommerce.exception.OrderNotPayableException;
import com.ecommerce.exception.PaymentFailedException;
import com.ecommerce.exception.ResourceNotFoundException;
import com.ecommerce.exception.UnauthorizedActionException;
import com.ecommerce.exception.UnsupportedPaymentMethodException;
import com.ecommerce.mapper.OrderMapper;
import com.ecommerce.repository.OrderRepository;
import com.ecommerce.service.DeliveryService;
import com.ecommerce.service.PaymentService;
import com.ecommerce.service.RazorpayService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

@Slf4j
@Service
public class PaymentServiceImpl implements PaymentService {
    private static final String CAPTURED = "captured";
    private static final String AUTHORIZED = "authorized";
    private static final int MESSAGE_LIMIT = 255;

    private final OrderRepository orderRepository;
    private final RazorpayService razorpayService;
    private final OrderMapper orderMapper;
    private final DeliveryService deliveryService;
    private final TransactionTemplate transactionTemplate;
    private final String keyId;

    public PaymentServiceImpl(OrderRepository orderRepository, RazorpayService razorpayService,
                              OrderMapper orderMapper, TransactionTemplate transactionTemplate,
                              DeliveryService deliveryService,
                              @Value("${app.razorpay.key-id}") String keyId) {
        this.orderRepository = orderRepository;
        this.razorpayService = razorpayService;
        this.orderMapper = orderMapper;
        this.transactionTemplate = transactionTemplate;
        this.deliveryService = deliveryService;
        this.keyId = keyId;
    }

    @Override
    public RazorpayOrderResponse createRazorpayOrder(Long orderId, User user) {
        PaymentSummaryResponse summary = findOwnOnlinePayment(orderId, user);
        requirePending(orderId, summary.orderStatus());
        long amount = toPaise(summary.totalAmount());
        String razorpayOrderId = summary.pgOrderId();
        if (razorpayOrderId == null) {
            String created = razorpayService.createOrder(amount, AppConstants.PAYMENT_CURRENCY, "order_" + orderId);
            razorpayOrderId = attachRazorpayOrder(orderId, created);
        }
        return new RazorpayOrderResponse(orderId, keyId, razorpayOrderId, amount, AppConstants.PAYMENT_CURRENCY);
    }

    @Override
    public OrderResponse verifyPayment(Long orderId, PaymentVerificationRequest request, User user) {
        PaymentSummaryResponse summary = findOwnOnlinePayment(orderId, user);
        String razorpayOrderId = summary.pgOrderId();
        if (razorpayOrderId == null || !razorpayOrderId.equals(request.razorpayOrderId())) {
            throw new PaymentFailedException(orderId, "the Razorpay order does not belong to this order");
        }
        if (!razorpayService.isValidPaymentSignature(
                razorpayOrderId, request.razorpayPaymentId(), request.razorpaySignature())) {
            throw new PaymentFailedException(orderId, "the payment signature is invalid");
        }
        if (summary.paymentStatus() == PaymentStatus.SUCCESS) {
            return currentOrder(orderId);
        }

        RazorpayPaymentResponse payment = razorpayService.fetchPayment(request.razorpayPaymentId());
        if (!razorpayOrderId.equals(payment.orderId()) || !coversAmount(payment, summary.totalAmount())) {
            throw new PaymentFailedException(orderId, "the payment does not match this order");
        }
        if (AUTHORIZED.equals(payment.status())) {
            return currentOrder(orderId);
        }
        if (!CAPTURED.equals(payment.status())) {
            throw new PaymentFailedException(orderId, "the payment is " + payment.status());
        }
        return transactionTemplate.execute(status -> {
            Order order = lockOrder(orderId);
            recordCapture(order, payment.id());
            return orderMapper.toResponse(order);
        });
    }

    @Override
    public void handleWebhook(byte[] body, String signature) {
        String payload = new String(body, StandardCharsets.UTF_8);
        if (!razorpayService.isValidWebhookSignature(payload, signature)) {
            throw new InvalidWebhookSignatureException();
        }
        RazorpayWebhookRequest webhook = razorpayService.parseWebhook(payload);
        boolean captured = "payment.captured".equals(webhook.event());
        if (!captured && !"payment.failed".equals(webhook.event())) {
            return;
        }
        RazorpayPaymentResponse payment = webhook.payment();
        Optional<Long> orderId = orderRepository.findOrderIdByPgOrderId(payment.orderId());
        if (orderId.isEmpty()) {
            log.warn("No order found for Razorpay order {} in {}", payment.orderId(), webhook.event());
            return;
        }
        transactionTemplate.executeWithoutResult(status -> {
            Order order = lockOrder(orderId.get());
            if (!captured) {
                recordFailure(order, payment);
            } else if (coversAmount(payment, order.getTotalAmount())) {
                recordCapture(order, payment.id());
            } else {
                log.error("Payment {} of {} {} does not match order {}",
                        payment.id(), payment.amount(), payment.currency(), order.getOrderId());
            }
        });
    }

    private String attachRazorpayOrder(Long orderId, String razorpayOrderId) {
        return transactionTemplate.execute(status -> {
            Order order = lockOrder(orderId);
            requirePending(orderId, order.getOrderStatus());
            Payment payment = order.getPayment();
            if (payment.getPgOrderId() == null) {
                payment.setPgOrderId(razorpayOrderId);
                payment.setPgName(PaymentProvider.RAZORPAY.name());
            }
            return payment.getPgOrderId();
        });
    }

    private void recordCapture(Order order, String paymentId) {
        Payment payment = order.getPayment();
        if (payment.getPaymentStatus() == PaymentStatus.SUCCESS) {
            if (!paymentId.equals(payment.getPgPaymentId())) {
                log.warn("Order {} was already paid, refund payment {} in the Razorpay dashboard",
                        order.getOrderId(), paymentId);
            }
            return;
        }
        payment.setPaymentStatus(PaymentStatus.SUCCESS);
        payment.setPgPaymentId(paymentId);
        payment.setPgStatus(CAPTURED);
        payment.setPgResponseMessage(null);
        if (order.getOrderStatus() == OrderStatus.PENDING) {
            order.setOrderStatus(OrderStatus.ACCEPTED);
            deliveryService.createForPaidOrder(order);
        } else if (order.getOrderStatus() == OrderStatus.CANCELLED) {
            payment.setPgResponseMessage("Paid after the order was cancelled, refund needed");
            log.warn("Order {} is cancelled, refund payment {} in the Razorpay dashboard",
                    order.getOrderId(), paymentId);
        }
    }

    private void recordFailure(Order order, RazorpayPaymentResponse failed) {
        Payment payment = order.getPayment();
        if (payment.getPaymentStatus() == PaymentStatus.SUCCESS) {
            return;
        }
        payment.setPaymentStatus(PaymentStatus.FAILED);
        payment.setPgPaymentId(failed.id());
        payment.setPgStatus(failed.status());
        String message = failed.errorDescription();
        payment.setPgResponseMessage(message == null || message.length() <= MESSAGE_LIMIT
                ? message
                : message.substring(0, MESSAGE_LIMIT));
    }

    private PaymentSummaryResponse findOwnOnlinePayment(Long orderId, User user) {
        PaymentSummaryResponse summary = orderRepository.findPaymentSummary(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", "orderId", orderId));
        if (!summary.userId().equals(user.getUserId())) {
            throw new UnauthorizedActionException("pay for", "order", orderId);
        }
        if (summary.paymentMethod() == PaymentMode.CASH_ON_DELIVERY) {
            throw new UnsupportedPaymentMethodException(summary.paymentMethod().name(), "CARD, UPI or WALLET");
        }
        return summary;
    }

    private OrderResponse currentOrder(Long orderId) {
        return transactionTemplate.execute(status -> orderMapper.toResponse(lockOrder(orderId)));
    }

    private Order lockOrder(Long orderId) {
        return orderRepository.findWithLockByOrderId(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", "orderId", orderId));
    }

    private void requirePending(Long orderId, OrderStatus status) {
        if (status != OrderStatus.PENDING) {
            throw new OrderNotPayableException(orderId, status.name());
        }
    }

    private boolean coversAmount(RazorpayPaymentResponse payment, BigDecimal totalAmount) {
        return payment.amount() == toPaise(totalAmount)
                && AppConstants.PAYMENT_CURRENCY.equals(payment.currency());
    }

    private long toPaise(BigDecimal amount) {
        return amount.movePointRight(2).longValueExact();
    }
}
