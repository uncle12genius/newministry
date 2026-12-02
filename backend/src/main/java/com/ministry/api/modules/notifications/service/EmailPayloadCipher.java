package com.ministry.api.modules.notifications.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ministry.api.config.AppProperties;
import com.ministry.api.modules.notifications.EmailMessage;
import com.ministry.api.modules.notifications.entity.EmailDeliveryLog;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;

@Component
public class EmailPayloadCipher {
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;
    private final SecretKeySpec key;
    private final ObjectMapper objectMapper;
    private final SecureRandom secureRandom = new SecureRandom();

    public EmailPayloadCipher(AppProperties appProperties, ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        try {
            byte[] decoded = Base64.getDecoder().decode(appProperties.emailDelivery().encryptionKey());
            if (decoded.length != 32) {
                throw new IllegalArgumentException("Email outbox encryption key must decode to 32 bytes");
            }
            this.key = new SecretKeySpec(decoded, "AES");
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("EMAIL_OUTBOX_ENCRYPTION_KEY must be Base64 for a 32-byte key", ex);
        }
    }

    public String encrypt(EmailMessage message) {
        try {
            byte[] nonce = new byte[NONCE_BYTES];
            secureRandom.nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, nonce));
            byte[] plaintext = objectMapper.writeValueAsBytes(new Payload(
                    message.to(), message.subject(), message.templateName(), message.variables()
            ));
            cipher.updateAAD(message.idempotencyKey().getBytes(StandardCharsets.UTF_8));
            byte[] encrypted = cipher.doFinal(plaintext);
            return Base64.getEncoder().encodeToString(ByteBuffer.allocate(nonce.length + encrypted.length)
                    .put(nonce).put(encrypted).array());
        } catch (GeneralSecurityException | JsonProcessingException ex) {
            throw new IllegalStateException("Unable to encrypt email delivery payload", ex);
        }
    }

    public EmailMessage decrypt(EmailDeliveryLog log) {
        try {
            byte[] data = Base64.getDecoder().decode(log.getPayloadEncrypted());
            ByteBuffer buffer = ByteBuffer.wrap(data);
            byte[] nonce = new byte[NONCE_BYTES];
            buffer.get(nonce);
            byte[] encrypted = new byte[buffer.remaining()];
            buffer.get(encrypted);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, nonce));
            cipher.updateAAD(log.getIdempotencyKey().getBytes(StandardCharsets.UTF_8));
            Payload payload = objectMapper.readValue(cipher.doFinal(encrypted), Payload.class);
            return new EmailMessage(payload.to(), payload.subject(), payload.templateName(), payload.variables(),
                    log.getNotificationType(), log.getRelatedOrderId(), log.getRelatedInvitationId(),
                    log.getIdempotencyKey());
        } catch (GeneralSecurityException | java.io.IOException | RuntimeException ex) {
            throw new IllegalStateException("Unable to decrypt queued email delivery payload", ex);
        }
    }

    private record Payload(String to, String subject, String templateName, Map<String, Object> variables) {}
}
