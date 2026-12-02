package com.ministry.api.modules.devotions.service;

import com.ministry.api.common.dto.PageResponse;
import com.ministry.api.modules.devotions.dto.CreateDevotionRequest;
import com.ministry.api.modules.devotions.dto.DevotionResponse;
import com.ministry.api.modules.devotions.dto.UpdateDevotionRequest;
import com.ministry.api.modules.devotions.dto.UpdateDevotionStatusRequest;
import com.ministry.api.modules.devotions.entity.DevotionStatus;
import com.ministry.api.security.service.AuthenticatedUser;

import java.time.LocalDate;
import java.util.List;

public interface DevotionService {
    PageResponse<DevotionResponse> listAdmin(
            String search, DevotionStatus status, LocalDate fromDate, LocalDate toDate, int page, int size
    );

    PageResponse<DevotionResponse> listPublic(
            String search, LocalDate fromDate, LocalDate toDate, int page, int size
    );

    DevotionResponse getAdmin(Long id);
    DevotionResponse getPublic(String slug);
    List<DevotionResponse> latest(int limit);
    DevotionResponse create(CreateDevotionRequest request, AuthenticatedUser actor, String ipAddress);
    DevotionResponse update(Long id, UpdateDevotionRequest request, AuthenticatedUser actor, String ipAddress);
    DevotionResponse updateStatus(
            Long id, UpdateDevotionStatusRequest request, AuthenticatedUser actor, String ipAddress
    );
    void delete(Long id, AuthenticatedUser actor, String ipAddress);
}
