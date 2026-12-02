package com.ministry.api.modules.orders.delivery.service;

import com.ministry.api.common.exception.ResourceNotFoundException;
import com.ministry.api.config.AppProperties;
import com.ministry.api.modules.books.entity.BookFormat;
import com.ministry.api.modules.notifications.EmailAttachment;
import com.ministry.api.modules.notifications.EmailMessage;
import com.ministry.api.modules.notifications.NotificationType;
import com.ministry.api.modules.orders.delivery.dto.PreparedEbookDelivery;
import com.ministry.api.modules.orders.delivery.entity.EbookDownloadToken;
import com.ministry.api.modules.orders.delivery.repository.EbookDownloadTokenRepository;
import com.ministry.api.modules.orders.entity.Order;
import com.ministry.api.modules.orders.entity.OrderItem;
import com.ministry.api.modules.orders.entity.OrderStatus;
import com.ministry.api.modules.orders.entity.PaymentStatus;
import com.ministry.api.modules.orders.repository.OrderItemRepository;
import com.ministry.api.modules.orders.repository.OrderRepository;
import com.ministry.api.modules.storage.FileStorageService;
import com.ministry.api.common.util.TokenHashUtils;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class EbookDeliveryService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final EbookDownloadTokenRepository tokenRepository;
    private final FileStorageService fileStorageService;
    private final AppProperties.EmailDeliveryProperties properties;
    private final String apiBasePath;

    public EbookDeliveryService(
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            EbookDownloadTokenRepository tokenRepository,
            FileStorageService fileStorageService,
            AppProperties appProperties
    ) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.tokenRepository = tokenRepository;
        this.fileStorageService = fileStorageService;
        this.properties = appProperties.emailDelivery();
        this.apiBasePath = appProperties.api().basePath();
    }

    @Transactional
    public PreparedEbookDelivery prepare(Long orderId, String idempotencyKey, boolean freeOnly) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        if (order.getOrderStatus() == OrderStatus.CANCELLED) {
            throw new IllegalStateException("eBook entitlement is no longer valid for this order");
        }

        List<OrderItem> entitledItems = orderItemRepository.findAllByOrderIdInOrderById(List.of(orderId)).stream()
                .filter(item -> item.getBookFormatSnapshot() == BookFormat.DIGITAL)
                .filter(item -> hasEligibleEntitlement(order, item))
                .filter(item -> !freeOnly || item.getUnitPrice().compareTo(BigDecimal.ZERO) == 0)
                .filter(item -> StringUtils.hasText(storageKey(item)))
                .toList();
        if (entitledItems.isEmpty()) {
            throw new IllegalStateException("No eligible eBook entitlement is available for this order");
        }

        List<Resource> resources = entitledItems.stream()
                .map(item -> fileStorageService.loadAsResource(storageKey(item)))
                .toList();
        long totalBytes = 0;
        for (Resource resource : resources) {
            long fileBytes = contentLength(resource);
            totalBytes = Long.MAX_VALUE - totalBytes < fileBytes ? Long.MAX_VALUE : totalBytes + fileBytes;
        }
        List<EmailAttachment> attachments = new ArrayList<>();
        List<Map<String, String>> links = new ArrayList<>();
        Instant expiresAt = Instant.now().plusSeconds(properties.ebookLinkExpirationHours() * 3600);

        if (totalBytes <= properties.maxEbookAttachmentBytes()) {
            for (int i = 0; i < entitledItems.size(); i++) {
                OrderItem item = entitledItems.get(i);
                Resource resource = resources.get(i);
                try {
                    attachments.add(new EmailAttachment(
                            attachmentName(item),
                            contentType(item),
                            resource.getContentAsByteArray()
                    ));
                } catch (IOException ex) {
                    throw new IllegalStateException("Unable to read an entitled eBook for delivery", ex);
                }
            }
        } else {
            for (OrderItem item : entitledItems) {
                String rawToken = TokenHashUtils.generateOpaqueToken(32);
                EbookDownloadToken token = new EbookDownloadToken();
                token.setTokenHash(TokenHashUtils.sha256Hex(rawToken));
                token.setOrderId(order.getId());
                token.setOrderItemId(item.getId());
                token.setExpiresAt(expiresAt);
                token.setMaxDownloads(properties.ebookLinkMaxDownloads());
                token.setCreatedAt(Instant.now());
                tokenRepository.save(token);
                String url = properties.publicApiBaseUrl().replaceAll("/+$", "")
                        + apiBasePath + "/downloads/ebooks/"
                        + URLEncoder.encode(rawToken, StandardCharsets.UTF_8);
                links.add(Map.of(
                        "bookName", item.getBookNameSnapshot(),
                        "url", url,
                        "expiresAt", expiresAt.toString()
                ));
            }
        }

        Map<String, Object> variables = Map.of(
                "customerName", order.getCustomerFullName(),
                "orderReference", order.getOrderReference(),
                "books", entitledItems.stream().map(OrderItem::getBookNameSnapshot).toList(),
                "downloadLinks", links,
                "hasDownloadLinks", !links.isEmpty(),
                "linkExpirationHours", properties.ebookLinkExpirationHours(),
                "attachedCount", attachments.size()
        );
        EmailMessage message = new EmailMessage(
                order.getCustomerEmail(),
                "Your eBooks are ready: " + order.getOrderReference(),
                "email/ebook-delivery",
                variables,
                NotificationType.EBOOK_DELIVERY,
                order.getId(),
                null,
                idempotencyKey
        );
        return new PreparedEbookDelivery(message, attachments);
    }

    @Transactional(readOnly = true)
    public boolean hasEligibleDigitalItems(Long orderId, boolean freeOnly) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        if (order.getOrderStatus() == OrderStatus.CANCELLED) {
            return false;
        }
        return orderItemRepository.findAllByOrderIdInOrderById(List.of(orderId)).stream()
                .anyMatch(item -> item.getBookFormatSnapshot() == BookFormat.DIGITAL
                        && hasEligibleEntitlement(order, item)
                        && (!freeOnly || item.getUnitPrice().compareTo(BigDecimal.ZERO) == 0)
                        && StringUtils.hasText(storageKey(item)));
    }

    @Transactional(readOnly = true)
    public EmailMessage createDeliveryJob(Long orderId, String idempotencyKey, boolean freeOnly) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        return new EmailMessage(
                order.getCustomerEmail(),
                "Your eBooks are ready: " + order.getOrderReference(),
                "email/ebook-delivery",
                Map.of("freeOnly", freeOnly),
                NotificationType.EBOOK_DELIVERY,
                order.getId(),
                null,
                idempotencyKey
        );
    }

    @Transactional
    public DownloadedEbook download(String rawToken) {
        String hash = TokenHashUtils.sha256Hex(rawToken);
        EbookDownloadToken token = tokenRepository.findByTokenHashForUpdate(hash)
                .orElseThrow(() -> new ResourceNotFoundException("Download link is invalid or has expired"));
        Instant now = Instant.now();
        if (token.getRevokedAt() != null
                || !token.getExpiresAt().isAfter(now)
                || token.getDownloadCount() >= token.getMaxDownloads()) {
            throw new ResourceNotFoundException("Download link is invalid or has expired");
        }
        Order order = orderRepository.findById(token.getOrderId())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        OrderItem item = orderItemRepository.findById(token.getOrderItemId())
                .orElseThrow(() -> new ResourceNotFoundException("Digital item not found"));
        if (!item.getOrder().getId().equals(order.getId())
                || item.getBookFormatSnapshot() != BookFormat.DIGITAL
                || order.getOrderStatus() == OrderStatus.CANCELLED
                || !hasEligibleEntitlement(order, item)
                || !StringUtils.hasText(storageKey(item))) {
            throw new ResourceNotFoundException("Download entitlement is no longer valid");
        }

        Resource resource = fileStorageService.loadAsResource(storageKey(item));
        token.setDownloadCount(token.getDownloadCount() + 1);
        return new DownloadedEbook(resource, attachmentName(item), contentType(item));
    }

    private boolean hasEligibleEntitlement(Order order, OrderItem item) {
        return order.getPaymentStatus() == PaymentStatus.PAID
                || item.getUnitPrice().compareTo(BigDecimal.ZERO) == 0;
    }

    private long contentLength(Resource resource) {
        try {
            return Math.max(0, resource.contentLength());
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to determine eBook size", ex);
        }
    }

    private String attachmentName(OrderItem item) {
        String extension = extension(storageKey(item));
        String base = item.getBookNameSnapshot().replaceAll("[^A-Za-z0-9._ -]", "_").trim();
        return (base.isBlank() ? "ebook" : base) + "." + extension;
    }

    private String contentType(OrderItem item) {
        return extension(storageKey(item)).equals("epub")
                ? "application/epub+zip" : "application/pdf";
    }

    private String storageKey(OrderItem item) {
        return StringUtils.hasText(item.getEbookFilePathSnapshot())
                ? item.getEbookFilePathSnapshot() : item.getBook().getEbookFilePath();
    }

    private String extension(String path) {
        String name = path.toLowerCase(Locale.ROOT);
        return name.endsWith(".epub") ? "epub" : "pdf";
    }

    public record DownloadedEbook(Resource resource, String filename, String contentType) {}
}
