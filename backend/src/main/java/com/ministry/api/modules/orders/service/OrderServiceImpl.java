package com.ministry.api.modules.orders.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ministry.api.audit.AuditAction;
import com.ministry.api.audit.AuditLogService;
import com.ministry.api.audit.AuditTargetType;
import com.ministry.api.common.dto.PageResponse;
import com.ministry.api.common.exception.BadRequestException;
import com.ministry.api.common.exception.ConflictException;
import com.ministry.api.common.exception.ResourceNotFoundException;
import com.ministry.api.config.AppProperties;
import com.ministry.api.modules.bookcategories.entity.BookCategoryStatus;
import com.ministry.api.modules.books.entity.Book;
import com.ministry.api.modules.books.entity.BookFormat;
import com.ministry.api.modules.books.entity.BookStatus;
import com.ministry.api.modules.books.repository.BookRepository;
import com.ministry.api.modules.orders.dto.CreateOrderRequest;
import com.ministry.api.modules.orders.dto.OrderItemResponse;
import com.ministry.api.modules.orders.dto.OrderResponse;
import com.ministry.api.modules.orders.dto.OrderReceiptResponse;
import com.ministry.api.modules.orders.dto.OrderStatusHistoryResponse;
import com.ministry.api.modules.orders.dto.RejectPaymentRequest;
import com.ministry.api.modules.orders.dto.UpdateOrderStatusRequest;
import com.ministry.api.modules.orders.dto.VerifyPaymentRequest;
import com.ministry.api.modules.orders.entity.Order;
import com.ministry.api.modules.orders.entity.OrderItem;
import com.ministry.api.modules.orders.entity.OrderStatus;
import com.ministry.api.modules.orders.entity.OrderStatusHistory;
import com.ministry.api.modules.orders.entity.PaymentMethod;
import com.ministry.api.modules.orders.entity.PaymentRecord;
import com.ministry.api.modules.orders.entity.PaymentStatus;
import com.ministry.api.modules.orders.event.OrderCreatedEvent;
import com.ministry.api.modules.orders.event.OrderCancelledEvent;
import com.ministry.api.modules.orders.event.PaymentVerifiedEvent;
import com.ministry.api.modules.orders.repository.OrderItemRepository;
import com.ministry.api.modules.orders.repository.OrderRepository;
import com.ministry.api.modules.orders.repository.OrderStatusHistoryRepository;
import com.ministry.api.modules.orders.repository.PaymentRecordRepository;
import com.ministry.api.security.service.AuthenticatedUser;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class OrderServiceImpl implements OrderService {

    private static final String SYSTEM_ACTOR = "SYSTEM";
    private static final BigDecimal MAX_ORDER_TOTAL = new BigDecimal("9999999999.99");

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final PaymentRecordRepository paymentRecordRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final BookRepository bookRepository;
    private final PaymentInstructionService paymentInstructionService;
    private final PaymentDataEncryptor paymentDataEncryptor;
    private final AuditLogService auditLogService;
    private final ObjectMapper objectMapper;
    private final AppProperties.OrderProperties orderProperties;
    private final ApplicationEventPublisher eventPublisher;

    public OrderServiceImpl(
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            PaymentRecordRepository paymentRecordRepository,
            OrderStatusHistoryRepository historyRepository,
            BookRepository bookRepository,
            PaymentInstructionService paymentInstructionService,
            PaymentDataEncryptor paymentDataEncryptor,
            AuditLogService auditLogService,
            ObjectMapper objectMapper,
            AppProperties appProperties,
            ApplicationEventPublisher eventPublisher
    ) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.paymentRecordRepository = paymentRecordRepository;
        this.historyRepository = historyRepository;
        this.bookRepository = bookRepository;
        this.paymentInstructionService = paymentInstructionService;
        this.paymentDataEncryptor = paymentDataEncryptor;
        this.auditLogService = auditLogService;
        this.objectMapper = objectMapper;
        this.orderProperties = appProperties.orders();
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional
    public OrderReceiptResponse checkout(CreateOrderRequest request, String idempotencyKey, String ipAddress) {
        validateCheckout(request, idempotencyKey);
        String requestHash = hashRequest(request);
        Order existing = orderRepository.findByIdempotencyKey(idempotencyKey).orElse(null);
        if (existing != null) {
            return existingResponse(existing, requestHash);
        }

        Map<Long, Integer> quantities = aggregateQuantities(request);
        List<Book> lockedBooks = bookRepository.findAllByIdForCheckout(
                quantities.keySet().stream().sorted().toList()
        );
        if (lockedBooks.size() != quantities.size()) {
            throw new ResourceNotFoundException("One or more selected books were not found");
        }

        existing = orderRepository.findByIdempotencyKeyForUpdate(idempotencyKey).orElse(null);
        if (existing != null) {
            return existingResponse(existing, requestHash);
        }

        Map<Long, Book> books = lockedBooks.stream().collect(Collectors.toMap(Book::getId, Function.identity()));
        boolean hasPhysical = false;
        BigDecimal subtotal = BigDecimal.ZERO.setScale(2);
        for (Map.Entry<Long, Integer> entry : quantities.entrySet()) {
            Book book = books.get(entry.getKey());
            if (book.getStatus() != BookStatus.PUBLISHED
                    || book.getCategory().getStatus() != BookCategoryStatus.ACTIVE) {
                throw new ConflictException("Selected book is not currently available for purchase");
            }
            int quantity = entry.getValue();
            if (book.getFormat() == BookFormat.PHYSICAL) {
                hasPhysical = true;
                if (book.getAvailableQuantity() == null || book.getAvailableQuantity() < quantity) {
                    throw new ConflictException("Insufficient stock for book " + book.getName());
                }
            }
            BigDecimal lineTotal = book.getPrice()
                    .multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.UNNECESSARY);
            if (lineTotal.compareTo(MAX_ORDER_TOTAL) > 0) {
                throw new BadRequestException("Order line total exceeds the supported monetary range");
            }
            subtotal = subtotal.add(lineTotal);
            if (subtotal.compareTo(MAX_ORDER_TOTAL) > 0) {
                throw new BadRequestException("Order total exceeds the supported monetary range");
            }
        }
        if (hasPhysical && (request.deliveryAddress() == null || request.deliveryAddress().isBlank())) {
            throw new BadRequestException("Delivery address is required for physical books");
        }
        boolean freeDigitalOrder = !hasPhysical && subtotal.signum() == 0;
        if (!freeDigitalOrder) {
            if (request.paymentMethod() == null) {
                throw new BadRequestException("Payment method is required for paid orders");
            }
            if ((request.paymentReference() == null || request.paymentReference().isBlank())
                    && (request.paymentConfirmationDetails() == null
                    || request.paymentConfirmationDetails().isBlank())) {
                throw new BadRequestException("Payment reference or payment confirmation details are required");
            }
            paymentInstructionService.requireEnabled(request.paymentMethod());
        }

        Instant now = Instant.now();
        Order order = new Order();
        order.setOrderReference("ORD-" + UUID.randomUUID().toString().replace("-", "").toUpperCase());
        order.setIdempotencyKey(idempotencyKey);
        order.setRequestHash(requestHash);
        order.setCustomerFullName(request.customerFullName().trim());
        order.setCustomerEmail(request.customerEmail().trim().toLowerCase(java.util.Locale.ROOT));
        order.setCustomerPhone(request.customerPhone().trim());
        order.setDeliveryAddress(hasPhysical ? request.deliveryAddress().trim() : null);
        order.setPaymentMethod(request.paymentMethod() == null ? PaymentMethod.OTHER : request.paymentMethod());
        order.setOrderStatus(freeDigitalOrder ? OrderStatus.CONFIRMED : OrderStatus.PENDING);
        order.setPaymentStatus(freeDigitalOrder ? PaymentStatus.PAID : PaymentStatus.AWAITING_VERIFICATION);
        order.setSubtotal(subtotal);
        order.setDeliveryFee(BigDecimal.ZERO.setScale(2));
        order.setTotal(subtotal);
        order.setCreatedAt(now);
        order.setUpdatedAt(now);
        if (hasPhysical) {
            order.setReservationExpiresAt(now.plus(orderProperties.reservationMinutes(), ChronoUnit.MINUTES));
        }

        for (Map.Entry<Long, Integer> entry : quantities.entrySet()) {
            Book book = books.get(entry.getKey());
            int quantity = entry.getValue();
            if (book.getFormat() == BookFormat.PHYSICAL) {
                book.setAvailableQuantity(book.getAvailableQuantity() - quantity);
            }
            OrderItem item = new OrderItem();
            item.setBook(book);
            item.setBookNameSnapshot(book.getName());
            item.setBookSlugSnapshot(book.getSlug());
            item.setBookFormatSnapshot(book.getFormat());
            item.setEbookFilePathSnapshot(
                    book.getFormat() == BookFormat.DIGITAL ? book.getEbookFilePath() : null
            );
            item.setUnitPrice(book.getPrice());
            item.setQuantity(quantity);
            item.setLineTotal(book.getPrice().multiply(BigDecimal.valueOf(quantity)).setScale(2));
            order.addItem(item);
        }

        if (!freeDigitalOrder) {
            PaymentRecord payment = new PaymentRecord();
            payment.setStatus(PaymentStatus.AWAITING_VERIFICATION);
            payment.setSubmittedReferenceEncrypted(paymentDataEncryptor.encrypt(normalize(request.paymentReference())));
            payment.setConfirmationDetailsEncrypted(
                    paymentDataEncryptor.encrypt(normalize(request.paymentConfirmationDetails()))
            );
            payment.setCreatedAt(now);
            order.addPaymentRecord(payment);
        }

        try {
            bookRepository.saveAll(lockedBooks);
            order = orderRepository.saveAndFlush(order);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Order could not be created because the idempotency key or order reference is already used");
        }
        addHistory(order, null, order.getOrderStatus(), order.getPaymentStatus(),
                null, "CUSTOMER", freeDigitalOrder
                        ? "Free digital order placed; no payment is due"
                        : "Order placed");
        auditLogService.record(
                null,
                "CUSTOMER",
                AuditAction.ORDER_CREATED,
                AuditTargetType.ORDER,
                order.getId().toString(),
                "Customer placed order " + order.getOrderReference(),
                Map.of("orderReference", order.getOrderReference(), "total", order.getTotal()),
                ipAddress
        );
        eventPublisher.publishEvent(new OrderCreatedEvent(
                order.getId(), order.getOrderReference(), order.getCustomerEmail(),
                order.getCustomerFullName(), order.getTotal()
        ));
        return toReceipt(order);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> listOrders(
            String search, OrderStatus orderStatus, PaymentStatus paymentStatus, int page, int size
    ) {
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 100)));
        Page<Order> orders = orderRepository.search(normalize(search), orderStatus, paymentStatus, pageable);
        Map<Long, List<OrderItem>> items = groupItems(orders.getContent());
        Map<Long, PaymentRecord> payments = latestPayments(orders.getContent());
        Map<Long, List<OrderStatusHistory>> histories = groupHistories(orders.getContent());
        List<OrderResponse> responses = orders.getContent().stream()
                .map(order -> toResponse(order, false, items.getOrDefault(order.getId(), List.of()),
                        payments.get(order.getId()), histories.getOrDefault(order.getId(), List.of())))
                .toList();
        return PageResponse.from(new PageImpl<>(responses, pageable, orders.getTotalElements()));
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse getOrder(Long id, boolean includePaymentEvidence) {
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        return toResponse(order, includePaymentEvidence);
    }

    @Override
    @Transactional
    public OrderResponse updateOrderStatus(
            Long id, UpdateOrderStatusRequest request, AuthenticatedUser actor, String ipAddress
    ) {
        Order order = lockOrder(id);
        OrderStatus previous = order.getOrderStatus();
        OrderStatus next = request.status();
        validateTransition(order, next);
        if (next == OrderStatus.CANCELLED) {
            releaseReservedStock(order);
            if (order.getPaymentStatus() == PaymentStatus.AWAITING_VERIFICATION) {
                order.setPaymentStatus(PaymentStatus.REJECTED);
                PaymentRecord payment = lockLatestPayment(order.getId());
                payment.setStatus(PaymentStatus.REJECTED);
                payment.setRejectionReason("Order cancelled; stock reservation released");
                payment.setReviewedByUserId(actor.getId());
                payment.setReviewedByEmail(actor.getUsername());
                payment.setReviewedAt(Instant.now());
                paymentRecordRepository.save(payment);
            }
        }
        order.setOrderStatus(next);
        order.setUpdatedAt(Instant.now());
        orderRepository.save(order);
        addHistory(order, previous, next, order.getPaymentStatus(), actor.getId(), actor.getUsername(), request.note());
        auditLogService.record(
                actor.getId(), actor.getUsername(), AuditAction.ORDER_STATUS_CHANGED, AuditTargetType.ORDER,
                order.getId().toString(), "Changed order status from " + previous + " to " + next,
                Map.of("fromStatus", previous.name(), "toStatus", next.name()), ipAddress
        );
        if (next == OrderStatus.CANCELLED) {
            eventPublisher.publishEvent(new OrderCancelledEvent(order.getId(), request.note()));
        }
        return toResponse(order, false);
    }

    @Override
    @Transactional(noRollbackFor = ReservationExpiredException.class)
    public OrderResponse verifyPayment(
            Long id, VerifyPaymentRequest request, AuthenticatedUser actor, String ipAddress
    ) {
        Order order = lockOrder(id);
        if (order.getPaymentStatus() != PaymentStatus.AWAITING_VERIFICATION
                || order.getOrderStatus() == OrderStatus.CANCELLED) {
            throw new ConflictException("This order is not awaiting payment verification");
        }
        if (order.getReservationExpiresAt() != null
                && !order.getReservationExpiresAt().isAfter(Instant.now())) {
            expireOrderReservation(order, SYSTEM_ACTOR);
            throw new ReservationExpiredException();
        }
        PaymentRecord payment = lockLatestPayment(order.getId());
        String referenceHash = paymentDataEncryptor.fingerprint(request.verifiedTransactionReference());
        if (paymentRecordRepository.existsByVerifiedReferenceHash(referenceHash)) {
            throw new ConflictException("This verified transaction reference has already been used");
        }

        order.setPaymentStatus(PaymentStatus.PAID);
        if (order.getOrderStatus() == OrderStatus.PENDING) {
            order.setOrderStatus(OrderStatus.CONFIRMED);
            addHistory(order, OrderStatus.PENDING, OrderStatus.CONFIRMED, PaymentStatus.PAID,
                    actor.getId(), actor.getUsername(),
                    request.note() == null ? "Payment verified" : request.note());
        } else {
            addHistory(order, order.getOrderStatus(), order.getOrderStatus(), PaymentStatus.PAID,
                    actor.getId(), actor.getUsername(),
                    request.note() == null ? "Payment verified" : request.note());
        }
        order.setReservationExpiresAt(null);
        order.setUpdatedAt(Instant.now());
        payment.setStatus(PaymentStatus.PAID);
        payment.setVerifiedReferenceHash(referenceHash);
        payment.setVerifiedReferenceEncrypted(paymentDataEncryptor.encrypt(request.verifiedTransactionReference()));
        payment.setReviewedByUserId(actor.getId());
        payment.setReviewedByEmail(actor.getUsername());
        payment.setReviewedAt(Instant.now());
        try {
            paymentRecordRepository.saveAndFlush(payment);
            orderRepository.save(order);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("This verified transaction reference has already been used");
        }
        auditLogService.record(
                actor.getId(), actor.getUsername(), AuditAction.PAYMENT_VERIFIED, AuditTargetType.ORDER,
                order.getId().toString(), "Verified payment for order " + order.getOrderReference(),
                Map.of("orderReference", order.getOrderReference()), ipAddress
        );
        eventPublisher.publishEvent(new PaymentVerifiedEvent(
                order.getId(), order.getOrderReference(), order.getCustomerEmail(),
                order.getCustomerFullName(), order.getTotal()
        ));
        return toResponse(order, false);
    }

    @Override
    @Transactional
    public OrderResponse rejectPayment(
            Long id, RejectPaymentRequest request, AuthenticatedUser actor, String ipAddress
    ) {
        Order order = lockOrder(id);
        if (order.getPaymentStatus() != PaymentStatus.AWAITING_VERIFICATION
                || order.getOrderStatus() == OrderStatus.CANCELLED) {
            throw new ConflictException("This order is not awaiting payment verification");
        }
        PaymentRecord payment = lockLatestPayment(order.getId());
        OrderStatus oldStatus = order.getOrderStatus();
        order.setPaymentStatus(PaymentStatus.REJECTED);
        payment.setStatus(PaymentStatus.REJECTED);
        payment.setRejectionReason(request.reason().trim());
        payment.setReviewedByUserId(actor.getId());
        payment.setReviewedByEmail(actor.getUsername());
        payment.setReviewedAt(Instant.now());
        if (order.getOrderStatus() == OrderStatus.PENDING) {
            order.setOrderStatus(OrderStatus.CANCELLED);
            releaseReservedStock(order);
        }
        order.setUpdatedAt(Instant.now());
        paymentRecordRepository.save(payment);
        orderRepository.save(order);
        if (oldStatus != order.getOrderStatus()) {
            addHistory(order, oldStatus, order.getOrderStatus(), PaymentStatus.REJECTED,
                    actor.getId(), actor.getUsername(), request.reason().trim());
            if (order.getOrderStatus() == OrderStatus.CANCELLED) {
                eventPublisher.publishEvent(new OrderCancelledEvent(order.getId(), request.reason().trim()));
            }
        }
        auditLogService.record(
                actor.getId(), actor.getUsername(), AuditAction.PAYMENT_REJECTED, AuditTargetType.ORDER,
                order.getId().toString(), "Rejected payment for order " + order.getOrderReference(),
                Map.of("orderReference", order.getOrderReference(), "reason", request.reason().trim()), ipAddress
        );
        return toResponse(order, false);
    }

    @Override
    @Transactional
    public void expireReservations() {
        Instant now = Instant.now();
        List<Order> expired = orderRepository.findExpiredReservationsForUpdate(
                OrderStatus.PENDING, PaymentStatus.AWAITING_VERIFICATION, now, PageRequest.of(0, 100)
        );
        for (Order order : expired) {
            expireOrderReservation(order, SYSTEM_ACTOR);
        }
    }

    private void validateCheckout(CreateOrderRequest request, String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > 100) {
            throw new BadRequestException("Idempotency-Key header is required and must be at most 100 characters");
        }
        if (request.items() == null || request.items().isEmpty()) {
            throw new BadRequestException("At least one book is required");
        }
    }

    private Map<Long, Integer> aggregateQuantities(CreateOrderRequest request) {
        Map<Long, Integer> quantities = new LinkedHashMap<>();
        for (var item : request.items()) {
            try {
                quantities.merge(item.bookId(), item.quantity(), Math::addExact);
            } catch (ArithmeticException ex) {
                throw new BadRequestException("Combined quantity for a book is too large");
            }
        }
        return quantities;
    }

    private String hashRequest(CreateOrderRequest request) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(objectMapper.writeValueAsBytes(request));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Unable to fingerprint checkout request", ex);
        }
    }

    private OrderReceiptResponse existingResponse(Order order, String requestHash) {
        if (!MessageDigest.isEqual(order.getRequestHash().getBytes(java.nio.charset.StandardCharsets.US_ASCII),
                requestHash.getBytes(java.nio.charset.StandardCharsets.US_ASCII))) {
            throw new ConflictException("Idempotency-Key has already been used with a different checkout request");
        }
        return toReceipt(order);
    }

    private void validateTransition(Order order, OrderStatus next) {
        OrderStatus current = order.getOrderStatus();
        boolean valid = switch (current) {
            case PENDING -> next == OrderStatus.CANCELLED;
            case CONFIRMED -> next == OrderStatus.PROCESSING
                    || (next == OrderStatus.CANCELLED && order.getTotal().signum() == 0);
            case PROCESSING -> next == OrderStatus.COMPLETED;
            case COMPLETED, CANCELLED -> false;
        };
        if (!valid) {
            throw new ConflictException("Invalid order status transition from " + current + " to " + next);
        }
        if (next == OrderStatus.CANCELLED
                && order.getPaymentStatus() == PaymentStatus.PAID
                && order.getTotal().signum() > 0) {
            throw new ConflictException("Paid orders cannot be cancelled without a refund workflow");
        }
    }

    private void releaseReservedStock(Order order) {
        if (order.getStockReleasedAt() != null) {
            return;
        }
        List<OrderItem> items = orderItemRepository.findAllByOrderIdInOrderById(List.of(order.getId()));
        List<Long> physicalBookIds = items.stream()
                .filter(item -> item.getBookFormatSnapshot() == BookFormat.PHYSICAL)
                .map(item -> item.getBook().getId()).distinct().sorted().toList();
        if (!physicalBookIds.isEmpty()) {
            List<Book> books = bookRepository.findAllByIdForCheckout(physicalBookIds);
            Map<Long, Book> byId = books.stream().collect(Collectors.toMap(Book::getId, Function.identity()));
            Map<Long, Integer> quantities = new HashMap<>();
            items.stream()
                    .filter(item -> item.getBookFormatSnapshot() == BookFormat.PHYSICAL)
                    .forEach(item -> quantities.merge(item.getBook().getId(), item.getQuantity(), Integer::sum));
            quantities.forEach((bookId, quantity) -> {
                Book book = byId.get(bookId);
                if (book != null) {
                    book.setAvailableQuantity(Math.addExact(book.getAvailableQuantity(), quantity));
                }
            });
            bookRepository.saveAll(books);
        }
        order.setStockReleasedAt(Instant.now());
    }

    private void expireOrderReservation(Order order, String actorEmail) {
        releaseReservedStock(order);
        order.setOrderStatus(OrderStatus.CANCELLED);
        order.setPaymentStatus(PaymentStatus.REJECTED);
        order.setUpdatedAt(Instant.now());
        orderRepository.save(order);
        PaymentRecord payment = lockLatestPayment(order.getId());
        payment.setStatus(PaymentStatus.REJECTED);
        payment.setRejectionReason("Payment reservation expired");
        payment.setReviewedAt(Instant.now());
        payment.setReviewedByEmail(actorEmail);
        paymentRecordRepository.save(payment);
        addHistory(order, OrderStatus.PENDING, OrderStatus.CANCELLED, PaymentStatus.REJECTED,
                null, actorEmail, "Unpaid stock reservation expired");
        auditLogService.record(
                null, actorEmail, AuditAction.ORDER_STATUS_CHANGED, AuditTargetType.ORDER,
                order.getId().toString(), "Expired unpaid order reservation " + order.getOrderReference(),
                Map.of("orderReference", order.getOrderReference()), null
        );
        eventPublisher.publishEvent(new OrderCancelledEvent(order.getId(), "The unpaid order reservation expired."));
    }

    private Order lockOrder(Long id) {
        return orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
    }

    private PaymentRecord lockLatestPayment(Long orderId) {
        return paymentRecordRepository.findByOrderIdForUpdate(orderId).stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Payment record not found"));
    }

    private void addHistory(
            Order order, OrderStatus from, OrderStatus to, PaymentStatus paymentStatus,
            Long actorId, String actorEmail, String note
    ) {
        OrderStatusHistory history = new OrderStatusHistory();
        history.setOrder(order);
        history.setFromStatus(from);
        history.setToStatus(to);
        history.setPaymentStatus(paymentStatus);
        history.setChangedByUserId(actorId);
        history.setChangedByEmail(actorEmail);
        history.setNote(note == null || note.isBlank() ? null : note.trim());
        history.setCreatedAt(Instant.now());
        historyRepository.save(history);
    }

    private OrderResponse toResponse(Order order, boolean includePaymentEvidence) {
        return toResponse(
                order,
                includePaymentEvidence,
                orderItemRepository.findAllByOrderIdInOrderById(List.of(order.getId())),
                locklessLatestPayment(order.getId()).orElse(null),
                historyRepository.findAllByOrderIdOrderByCreatedAtAsc(order.getId())
        );
    }

    private OrderReceiptResponse toReceipt(Order order) {
        List<OrderItem> items = orderItemRepository.findAllByOrderIdInOrderById(List.of(order.getId()));
        return new OrderReceiptResponse(
                order.getOrderReference(), order.getOrderStatus(), order.getPaymentStatus(),
                order.getSubtotal(), order.getDeliveryFee(), order.getTotal(),
                order.getReservationExpiresAt(), order.getCreatedAt(),
                items.stream().map(this::toItemResponse).toList()
        );
    }

    private OrderResponse toResponse(
            Order order,
            boolean includePaymentEvidence,
            List<OrderItem> items,
            PaymentRecord payment,
            List<OrderStatusHistory> history
    ) {
        return new OrderResponse(
                order.getId(),
                order.getOrderReference(),
                order.getCustomerFullName(),
                order.getCustomerEmail(),
                order.getCustomerPhone(),
                order.getDeliveryAddress(),
                order.getPaymentMethod(),
                order.getOrderStatus(),
                order.getPaymentStatus(),
                order.getSubtotal(),
                order.getDeliveryFee(),
                order.getTotal(),
                order.getReservationExpiresAt(),
                order.getCreatedAt(),
                items.stream().map(this::toItemResponse).toList(),
                history.stream().map(this::toHistoryResponse).toList(),
                includePaymentEvidence && payment != null
                        ? paymentDataEncryptor.decrypt(payment.getSubmittedReferenceEncrypted()) : null,
                includePaymentEvidence && payment != null
                        ? paymentDataEncryptor.decrypt(payment.getConfirmationDetailsEncrypted()) : null,
                includePaymentEvidence && payment != null
                        ? paymentDataEncryptor.decrypt(payment.getVerifiedReferenceEncrypted()) : null
        );
    }

    private OrderItemResponse toItemResponse(OrderItem item) {
        return new OrderItemResponse(
                item.getBook().getId(), item.getBookNameSnapshot(), item.getBookSlugSnapshot(),
                item.getBookFormatSnapshot(), item.getUnitPrice(), item.getQuantity(), item.getLineTotal()
        );
    }

    private OrderStatusHistoryResponse toHistoryResponse(OrderStatusHistory history) {
        return new OrderStatusHistoryResponse(
                history.getFromStatus(), history.getToStatus(), history.getPaymentStatus(),
                history.getChangedByEmail(), history.getNote(), history.getCreatedAt()
        );
    }

    private java.util.Optional<PaymentRecord> locklessLatestPayment(Long orderId) {
        return paymentRecordRepository.findFirstByOrderIdOrderByCreatedAtDesc(orderId);
    }

    private Map<Long, List<OrderItem>> groupItems(List<Order> orders) {
        if (orders.isEmpty()) {
            return Map.of();
        }
        return orderItemRepository.findAllByOrderIdInOrderById(
                        orders.stream().map(Order::getId).toList())
                .stream().collect(Collectors.groupingBy(item -> item.getOrder().getId()));
    }

    private Map<Long, PaymentRecord> latestPayments(List<Order> orders) {
        Map<Long, PaymentRecord> results = new HashMap<>();
        if (orders.isEmpty()) {
            return results;
        }
        paymentRecordRepository.findAllByOrderIdInOrderByCreatedAtDesc(
                        orders.stream().map(Order::getId).toList())
                .forEach(payment -> results.putIfAbsent(payment.getOrder().getId(), payment));
        return results;
    }

    private Map<Long, List<OrderStatusHistory>> groupHistories(List<Order> orders) {
        Map<Long, List<OrderStatusHistory>> results = new HashMap<>();
        if (orders.isEmpty()) {
            return results;
        }
        historyRepository.findAllByOrderIdInOrderByCreatedAtAsc(
                        orders.stream().map(Order::getId).toList())
                .forEach(history ->
                        results.computeIfAbsent(history.getOrder().getId(), ignored -> new ArrayList<>()).add(history));
        return results;
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
