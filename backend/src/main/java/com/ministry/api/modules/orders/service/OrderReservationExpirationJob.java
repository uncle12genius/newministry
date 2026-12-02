package com.ministry.api.modules.orders.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class OrderReservationExpirationJob {

    private final OrderService orderService;

    public OrderReservationExpirationJob(OrderService orderService) {
        this.orderService = orderService;
    }

    @Scheduled(fixedDelayString = "${app.orders.reservation-sweep-ms:60000}")
    public void releaseExpiredReservations() {
        orderService.expireReservations();
    }
}
