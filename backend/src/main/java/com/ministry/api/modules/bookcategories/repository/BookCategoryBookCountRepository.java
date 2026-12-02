package com.ministry.api.modules.bookcategories.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
public class BookCategoryBookCountRepository {

    private final JdbcTemplate jdbcTemplate;

    public BookCategoryBookCountRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Map<Long, Long> countBooksByCategory(Collection<Long> categoryIds) {
        if (categoryIds.isEmpty()) {
            return Map.of();
        }

        List<Long> ids = List.copyOf(categoryIds);
        Map<Long, Long> counts = new HashMap<>();
        ids.forEach(id -> counts.put(id, 0L));
        String placeholders = String.join(",", java.util.Collections.nCopies(ids.size(), "?"));
        String sql = "SELECT category_id, COUNT(*) AS books_count FROM books "
                + "WHERE category_id IN (" + placeholders + ") GROUP BY category_id";
        RowCallbackHandler countRows = rs ->
                counts.put(rs.getLong("category_id"), rs.getLong("books_count"));
        jdbcTemplate.query(sql, countRows, ids.toArray());
        return counts;
    }
}
