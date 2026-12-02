package com.ministry.api.modules.orders.event;

import com.ministry.api.modules.notifications.EmailMessage;
import com.ministry.api.modules.notifications.EmailService;
import com.ministry.api.modules.notifications.NotificationType;
import com.ministry.api.modules.notifications.repository.EmailDeliveryLogRepository;
import com.ministry.api.modules.orders.delivery.service.EbookDeliveryService;
import com.ministry.api.modules.orders.entity.Order;
import com.ministry.api.modules.orders.entity.OrderItem;
import com.ministry.api.modules.orders.entity.PaymentSettings;
import com.ministry.api.modules.orders.repository.OrderItemRepository;
import com.ministry.api.modules.orders.repository.OrderNotificationRecipientRepository;
import com.ministry.api.modules.orders.repository.OrderRepository;
import com.ministry.api.modules.orders.repository.PaymentSettingsRepository;
import com.ministry.api.common.util.TokenHashUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;
import java.util.Map;

@Component
public class OrderEmailEventListener {

    private static final Logger log = LoggerFactory.getLogger(OrderEmailEventListener.class);

    private final EmailService emailService;
    private final OrderNotificationRecipientRepository recipientRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final PaymentSettingsRepository paymentSettingsRepository;
    private final EbookDeliveryService ebookDeliveryService;
    private final EmailDeliveryLogRepository emailDeliveryLogRepository;

    public OrderEmailEventListener(
            EmailService emailService,
            OrderNotificationRecipientRepository recipientRepository,
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            PaymentSettingsRepository paymentSettingsRepository,
            EbookDeliveryService ebookDeliveryService,
            EmailDeliveryLogRepository emailDeliveryLogRepository
    ) {
        this.emailService = emailService;
        this.recipientRepository = recipientRepository;
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.paymentSettingsRepository = paymentSettingsRepository;
        this.ebookDeliveryService = ebookDeliveryService;
        this.emailDeliveryLogRepository = emailDeliveryLogRepository;
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onOrderCreated(OrderCreatedEvent event) {
        Order order = orderRepository.findById(event.orderId()).orElseThrow();
        List<OrderItem> items = orderItemRepository.findAllByOrderIdInOrderById(List.of(order.getId()));
        PaymentSettings settings = order.getPaymentStatus()
                == com.ministry.api.modules.orders.entity.PaymentStatus.AWAITING_VERIFICATION
                ? paymentSettingsRepository.findByMethod(order.getPaymentMethod()).orElse(null) : null;
        String instructions = order.getPaymentStatus()
                == com.ministry.api.modules.orders.entity.PaymentStatus.PAID
                ? "No payment is due for this free digital order."
                : settings != null && settings.isEnabled()
                    ? settings.getDisplayName() + ": " + settings.getPublicInstructions()
                    : "Please contact the ministry if you need payment instructions.";
        emailService.sendTemplatedEmail(new EmailMessage(
                order.getCustomerEmail(),
                "Order received: " + order.getOrderReference(),
                "email/order-confirmation",
                Map.of(
                        "customerName", order.getCustomerFullName(),
                        "orderReference", order.getOrderReference(),
                        "books", items.stream().map(item -> Map.of(
                                "name", item.getBookNameSnapshot(),
                                "quantity", item.getQuantity(),
                                "lineTotal", item.getLineTotal()
                        )).toList(),
                        "total", order.getTotal(),
                        "paymentStatus", order.getPaymentStatus().name(),
                        "paymentInstructions", instructions
                ),
                NotificationType.ORDER_CONFIRMATION,
                order.getId(),
                null,
                "order-confirmation:" + order.getId()
        ));

        if (order.getPaymentStatus()
                == com.ministry.api.modules.orders.entity.PaymentStatus.AWAITING_VERIFICATION) {
            var recipients = recipientRepository.findActivePaymentReviewers();
            if (recipients.isEmpty()) {
                log.warn("No active administrator has PAYMENT_VERIFY permission; order {} awaits manual review",
                        order.getOrderReference());
            }
            for (String recipient : recipients) {
                emailService.sendTemplatedEmail(new EmailMessage(
                    recipient,
                    "Payment verification required: " + order.getOrderReference(),
                    "email/payment-verification-required",
                    Map.of("orderReference", order.getOrderReference(), "total", order.getTotal()),
                    NotificationType.PAYMENT_REVIEW,
                    order.getId(),
                    null,
                    "payment-review:" + order.getId() + ":"
                            + TokenHashUtils.sha256Hex(recipient.toLowerCase(java.util.Locale.ROOT))
                ));
            }
        }

        boolean freeDigitalOnlyOrder = !items.isEmpty()
                && order.getTotal().signum() == 0
                && items.stream().allMatch(item -> item.getBookFormatSnapshot()
                == com.ministry.api.modules.books.entity.BookFormat.DIGITAL);
        if (freeDigitalOnlyOrder && ebookDeliveryService.hasEligibleDigitalItems(order.getId(), true)) {
            emailService.sendTemplatedEmail(ebookDeliveryService.createDeliveryJob(
                    order.getId(), "ebook-delivery:free:" + order.getId(), true
            ));
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onPaymentVerified(PaymentVerifiedEvent event) {
        emailService.sendTemplatedEmail(new EmailMessage(
                event.customerEmail(),
                "Payment confirmed: " + event.orderReference(),
                "email/payment-verified",
                Map.of(
                        "customerName", event.customerName(),
                        "orderReference", event.orderReference(),
                        "total", event.total()
                ),
                NotificationType.PAYMENT_VERIFICATION,
                event.orderId(),
                null,
                "payment-confirmation:" + event.orderId()
        ));
        if (ebookDeliveryService.hasEligibleDigitalItems(event.orderId(), false)
                && !emailDeliveryLogRepository.existsByRelatedOrderIdAndNotificationType(
                event.orderId(), NotificationType.EBOOK_DELIVERY)) {
            emailService.sendTemplatedEmail(ebookDeliveryService.createDeliveryJob(
                    event.orderId(), "ebook-delivery:paid:" + event.orderId(), false
            ));
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onOrderCancelled(OrderCancelledEvent event) {
        Order order = orderRepository.findById(event.orderId()).orElseThrow();
        emailService.sendTemplatedEmail(new EmailMessage(
                order.getCustomerEmail(),
                "Order cancelled: " + order.getOrderReference(),
                "email/order-cancelled",
                Map.of(
                        "customerName", order.getCustomerFullName(),
                        "orderReference", order.getOrderReference(),
                        "reason", event.reason() == null || event.reason().isBlank()
                                ? "The order was cancelled." : event.reason()
                ),
                NotificationType.ORDER_CANCELLATION,
                order.getId(),
                null,
                "order-cancelled:" + order.getId()
        ));
    }
}
