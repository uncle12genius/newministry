package com.ministry.api.modules.devotions.entity;

import com.ministry.api.audit.BaseAuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "devotions")
public class Devotion extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "title", nullable = false, length = 240)
    private String title;

    @Column(name = "slug", nullable = false, unique = true, length = 260)
    private String slug;

    @Column(name = "devotion_date", nullable = false)
    private LocalDate devotionDate;

    @Column(name = "content", nullable = false, columnDefinition = "MEDIUMTEXT")
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private DevotionStatus status = DevotionStatus.DRAFT;

    @Column(name = "published_at")
    private Instant publishedAt;

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getSlug() { return slug; }
    public void setSlug(String slug) { this.slug = slug; }
    public LocalDate getDevotionDate() { return devotionDate; }
    public void setDevotionDate(LocalDate devotionDate) { this.devotionDate = devotionDate; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public DevotionStatus getStatus() { return status; }
    public void setStatus(DevotionStatus status) { this.status = status; }
    public Instant getPublishedAt() { return publishedAt; }
    public void setPublishedAt(Instant publishedAt) { this.publishedAt = publishedAt; }
}
