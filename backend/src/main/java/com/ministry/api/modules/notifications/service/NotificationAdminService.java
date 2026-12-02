package com.ministry.api.modules.notifications.service;

import com.ministry.api.common.dto.PageResponse;
import com.ministry.api.common.exception.ConflictException;
import com.ministry.api.modules.notifications.EmailDeliveryStatus;
import com.ministry.api.modules.notifications.EmailService;
import com.ministry.api.modules.notifications.NotificationType;
import com.ministry.api.modules.notifications.dto.EmailDeliveryResponse;
import com.ministry.api.modules.notifications.entity.EmailDeliveryLog;
import com.ministry.api.modules.notifications.repository.EmailDeliveryLogRepository;
import com.ministry.api.modules.orders.delivery.service.EbookDeliveryService;
import com.ministry.api.modules.orders.repository.OrderRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class NotificationAdminService {
    private static final List<EmailDeliveryStatus> ACTIVE_DELIVERY_STATUSES =
            List.of(EmailDeliveryStatus.PENDING, EmailDeliveryStatus.PROCESSING);

    private final EmailDeliveryLogRepository deliveryRepository;
    private final EmailDeliveryStateService stateService;
    private final EbookDeliveryService ebookDeliveryService;
    private final EmailService emailService;
    private final OrderRepository orderRepository;

    public NotificationAdminService(
            EmailDeliveryLogRepository deliveryRepository,
            EmailDeliveryStateService stateService,
            EbookDeliveryService ebookDeliveryService,
            EmailService emailService,
            OrderRepository orderRepository
    ) {
        this.deliveryRepository = deliveryRepository;
        this.stateService = stateService;
        this.ebookDeliveryService = ebookDeliveryService;
        this.emailService = emailService;
        this.orderRepository = orderRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<EmailDeliveryResponse> orderDeliveries(Long orderId, int page, int size) {
        if (!orderRepository.existsById(orderId)) {
            throw new com.ministry.api.common.exception.ResourceNotFoundException("Order not found");
        }
        Page<EmailDeliveryLog> result = deliveryRepository.findByRelatedOrderIdOrderByCreatedAtDesc(
                orderId, pageRequest(page, size)
        );
        return PageResponse.from(result.map(this::toResponse));
    }

    @Transactional(readOnly = true)
    public PageResponse<EmailDeliveryResponse> notificationHistory(int page, int size) {
        return PageResponse.from(deliveryRepository.findAllByOrderByCreatedAtDesc(pageRequest(page, size))
                .map(this::toResponse));
    }

    @Transactional
    public EmailDeliveryResponse retry(Long deliveryId) {
        return toResponse(stateService.retry(deliveryId));
    }

    @Transactional
    public void resendEbooks(Long orderId) {
        if (!ebookDeliveryService.hasEligibleDigitalItems(orderId, false)) {
            throw new ConflictException("Order has no currently eligible digital items");
        }
        if (deliveryRepository.existsByRelatedOrderIdAndNotificationTypeAndDeliveryStatusIn(
                orderId, NotificationType.EBOOK_DELIVERY, ACTIVE_DELIVERY_STATUSES
        )) {
            throw new ConflictException("An eBook delivery is already pending or processing for this order");
        }
        String key = "ebook-delivery:manual:" + orderId + ":" + UUID.randomUUID();
        emailService.sendTemplatedEmail(ebookDeliveryService.createDeliveryJob(orderId, key, false));
    }

    private PageRequest pageRequest(int page, int size) {
        return PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 100)));
    }

    private EmailDeliveryResponse toResponse(EmailDeliveryLog delivery) {
        return new EmailDeliveryResponse(
                delivery.getId(),
                delivery.getNotificationType(),
                delivery.getRecipient(),
                delivery.getRelatedOrderId(),
                delivery.getRelatedInvitationId(),
                delivery.getDeliveryStatus(),
                delivery.getAttemptCount(),
                delivery.getCreatedAt(),
                delivery.getLastAttemptAt(),
                delivery.getSentAt(),
                delivery.getNextAttemptAt(),
                delivery.getLastErrorCode(),
                delivery.getLastErrorMessage()
        );
    }
}
