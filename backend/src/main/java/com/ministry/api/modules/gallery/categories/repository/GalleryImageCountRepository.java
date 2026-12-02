package com.ministry.api.modules.gallery.categories.repository;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

@Repository
public class GalleryImageCountRepository {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public GalleryImageCountRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Map<Long, Long> countImagesByCategory(List<Long> categoryIds) {
        if (categoryIds.isEmpty()) {
            return Map.of();
        }

        return jdbcTemplate.query("""
                SELECT category_id, COUNT(*) AS image_count
                FROM gallery_images
                WHERE category_id IN (:categoryIds)
                GROUP BY category_id
                """,
                new MapSqlParameterSource("categoryIds", categoryIds),
                resultSet -> {
                    Map<Long, Long> counts = new java.util.HashMap<>();
                    while (resultSet.next()) {
                        counts.put(resultSet.getLong("category_id"), resultSet.getLong("image_count"));
                    }
                    return counts;
                });
    }

}
