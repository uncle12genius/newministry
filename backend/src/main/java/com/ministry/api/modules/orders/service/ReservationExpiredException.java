package com.ministry.api.modules.orders.service;

import com.ministry.api.common.exception.ConflictException;

public class ReservationExpiredException extends ConflictException {
    public ReservationExpiredException() {
        super("The unpaid stock reservation for this order has expired");
    }
}
