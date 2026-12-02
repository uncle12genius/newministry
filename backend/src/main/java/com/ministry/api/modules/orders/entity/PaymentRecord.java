package com.ministry.api.modules.orders.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

@Entity
@Table(name = "payment_records", uniqueConstraints =
        @UniqueConstraint(name = "uk_payment_verified_reference", columnNames = "verified_reference_hash"))
public class PaymentRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 40)
    private PaymentStatus status;

    @Column(name = "submitted_reference_encrypted", columnDefinition = "TEXT")
    private String submittedReferenceEncrypted;

    @Column(name = "confirmation_details_encrypted", columnDefinition = "MEDIUMTEXT")
    private String confirmationDetailsEncrypted;

    @Column(name = "verified_reference_hash", columnDefinition = "CHAR(64)")
    private String verifiedReferenceHash;

    @Column(name = "verified_reference_encrypted", columnDefinition = "TEXT")
    private String verifiedReferenceEncrypted;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "reviewed_by_user_id")
    private Long reviewedByUserId;

    @Column(name = "reviewed_by_email", length = 150)
    private String reviewedByEmail;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public PaymentRecord() {}

    public Long getId() { return id; }
    public Order getOrder() { return order; }
    public void setOrder(Order order) { this.order = order; }
    public PaymentStatus getStatus() { return status; }
    public void setStatus(PaymentStatus status) { this.status = status; }
    public String getSubmittedReferenceEncrypted() { return submittedReferenceEncrypted; }
    public void setSubmittedReferenceEncrypted(String value) { submittedReferenceEncrypted = value; }
    public String getConfirmationDetailsEncrypted() { return confirmationDetailsEncrypted; }
    public void setConfirmationDetailsEncrypted(String value) { confirmationDetailsEncrypted = value; }
    public String getVerifiedReferenceHash() { return verifiedReferenceHash; }
    public void setVerifiedReferenceHash(String value) { verifiedReferenceHash = value; }
    public String getVerifiedReferenceEncrypted() { return verifiedReferenceEncrypted; }
    public void setVerifiedReferenceEncrypted(String value) { verifiedReferenceEncrypted = value; }
    public String getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(String rejectionReason) { this.rejectionReason = rejectionReason; }
    public Long getReviewedByUserId() { return reviewedByUserId; }
    public void setReviewedByUserId(Long reviewedByUserId) { this.reviewedByUserId = reviewedByUserId; }
    public String getReviewedByEmail() { return reviewedByEmail; }
    public void setReviewedByEmail(String reviewedByEmail) { this.reviewedByEmail = reviewedByEmail; }
    public Instant getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(Instant reviewedAt) { this.reviewedAt = reviewedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
