package com.ministry.api.modules.devotions.mapper;

import com.ministry.api.modules.devotions.dto.DevotionResponse;
import com.ministry.api.modules.devotions.entity.Devotion;
import org.springframework.stereotype.Component;

@Component
public class DevotionMapper {

    public DevotionResponse toResponse(Devotion devotion) {
        return new DevotionResponse(
                devotion.getId(),
                devotion.getTitle(),
                devotion.getSlug(),
                devotion.getDevotionDate(),
                devotion.getContent(),
                devotion.getStatus(),
                devotion.getPublishedAt(),
                devotion.getCreatedBy(),
                devotion.getCreatedAt(),
                devotion.getUpdatedAt()
        );
    }
}
