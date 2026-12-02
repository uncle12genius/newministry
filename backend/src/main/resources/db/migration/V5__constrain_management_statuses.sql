ALTER TABLE user_invitations
    ADD CONSTRAINT chk_user_invitations_status
        CHECK (status IN ('PENDING', 'ACCEPTED', 'EXPIRED', 'REVOKED')),
    ADD CONSTRAINT chk_user_invitations_email_status
        CHECK (email_delivery_status IN ('PENDING', 'SENT', 'FAILED')),
    ADD CONSTRAINT chk_user_invitations_email_attempts
        CHECK (email_delivery_attempts >= 0);
