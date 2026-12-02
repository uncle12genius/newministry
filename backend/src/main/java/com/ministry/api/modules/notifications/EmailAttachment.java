package com.ministry.api.modules.notifications;

public record EmailAttachment(String filename, String contentType, byte[] content) {}
