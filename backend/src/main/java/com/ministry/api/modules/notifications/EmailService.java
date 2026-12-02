package com.ministry.api.modules.notifications;

public interface EmailService {
    void sendTemplatedEmail(EmailMessage message);
    void cancelPendingInvitationEmails(Long invitationId);
}
