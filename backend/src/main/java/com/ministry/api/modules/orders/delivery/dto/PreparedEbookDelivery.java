package com.ministry.api.modules.orders.delivery.dto;

import com.ministry.api.modules.notifications.EmailAttachment;
import com.ministry.api.modules.notifications.EmailMessage;

import java.util.List;

public record PreparedEbookDelivery(EmailMessage message, List<EmailAttachment> attachments) {}
