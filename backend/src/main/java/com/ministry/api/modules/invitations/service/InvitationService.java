package com.ministry.api.modules.invitations.service;

import com.ministry.api.common.dto.PageResponse;
import com.ministry.api.modules.invitations.InvitationStatus;
import com.ministry.api.modules.invitations.dto.CreateInvitationRequest;
import com.ministry.api.modules.invitations.dto.InvitationResponse;
import com.ministry.api.security.service.AuthenticatedUser;

public interface InvitationService {

    InvitationResponse create(CreateInvitationRequest request, AuthenticatedUser actor, String clientIp);

    PageResponse<InvitationResponse> list(InvitationStatus status, int page, int size);

    InvitationResponse resend(Long invitationId, AuthenticatedUser actor, String clientIp);

    void revoke(Long invitationId, AuthenticatedUser actor, String clientIp);
}
