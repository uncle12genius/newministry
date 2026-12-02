package com.ministry.api.modules.devotions.controller;

import com.ministry.api.common.dto.PageResponse;
import com.ministry.api.common.response.ApiResponse;
import com.ministry.api.modules.devotions.dto.DevotionResponse;
import com.ministry.api.modules.devotions.service.DevotionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("${app.api.base-path}/devotions")
@Tag(name = "Public Devotions", description = "Publicly available daily devotions")
public class PublicDevotionController {

    private final DevotionService devotionService;

    public PublicDevotionController(DevotionService devotionService) {
        this.devotionService = devotionService;
    }

    @GetMapping
    @Operation(summary = "List published devotions")
    public ResponseEntity<ApiResponse<PageResponse<DevotionResponse>>> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                devotionService.listPublic(search, fromDate, toDate, page, size),
                "Published devotions retrieved"
        ));
    }

    @GetMapping("/latest")
    @Operation(summary = "Retrieve the latest published devotions")
    public ResponseEntity<ApiResponse<List<DevotionResponse>>> latest(
            @RequestParam(defaultValue = "1") @Min(1) @Max(100) int limit
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                devotionService.latest(limit), "Latest published devotions retrieved"
        ));
    }

    @GetMapping("/{slug}")
    @Operation(summary = "Retrieve a published devotion by slug")
    public ResponseEntity<ApiResponse<DevotionResponse>> get(@PathVariable String slug) {
        return ResponseEntity.ok(ApiResponse.ok(
                devotionService.getPublic(slug), "Published devotion retrieved"
        ));
    }
}
