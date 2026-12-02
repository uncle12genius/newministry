package com.ministry.api.modules.invitations.repository;

import com.ministry.api.modules.invitations.InvitationStatus;
import com.ministry.api.modules.invitations.entity.UserInvitation;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface UserInvitationRepository extends JpaRepository<UserInvitation, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {"user", "assignedRoles", "assignedRoles.permissions"})
    @Query("SELECT i FROM UserInvitation i WHERE i.tokenHash = :tokenHash")
    Optional<UserInvitation> findByTokenHashForUpdate(@Param("tokenHash") String tokenHash);

    @EntityGraph(attributePaths = {"assignedRoles"})
    Optional<UserInvitation> findWithRolesByTokenHash(String tokenHash);

    @EntityGraph(attributePaths = {"user", "invitedBy", "revokedBy", "assignedRoles"})
    Optional<UserInvitation> findWithDetailsById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {"user", "invitedBy", "revokedBy", "assignedRoles"})
    @Query("SELECT i FROM UserInvitation i WHERE i.id = :id")
    Optional<UserInvitation> findByIdForUpdate(@Param("id") Long id);

    @Query("SELECT COUNT(i) > 0 FROM UserInvitation i WHERE LOWER(i.email) = LOWER(:email) AND i.status = 'PENDING' AND i.expiresAt > :now")
    boolean existsActivePendingByEmail(@Param("email") String email, @Param("now") Instant now);

    @Query("SELECT COUNT(DISTINCT i) FROM UserInvitation i JOIN i.assignedRoles r WHERE r.id = :roleId AND i.status = 'PENDING' AND i.expiresAt > :now")
    long countPendingByRoleId(@Param("roleId") Long roleId, @Param("now") Instant now);

    @Query("SELECT COUNT(DISTINCT i) FROM UserInvitation i JOIN i.assignedRoles r WHERE r.id = :roleId")
    long countByAssignedRoleId(@Param("roleId") Long roleId);

    @EntityGraph(attributePaths = {"invitedBy", "revokedBy", "assignedRoles"})
    Page<UserInvitation> findAllByOrderByCreatedAtDesc(Pageable pageable);

    @EntityGraph(attributePaths = {"invitedBy", "revokedBy", "assignedRoles"})
    @Query("SELECT i FROM UserInvitation i WHERE i.status = 'PENDING' AND i.expiresAt > :now ORDER BY i.createdAt DESC")
    Page<UserInvitation> findPending(@Param("now") Instant now, Pageable pageable);

    @EntityGraph(attributePaths = {"invitedBy", "revokedBy", "assignedRoles"})
    @Query("SELECT i FROM UserInvitation i WHERE i.status = 'EXPIRED' OR (i.status = 'PENDING' AND i.expiresAt <= :now) ORDER BY i.createdAt DESC")
    Page<UserInvitation> findExpired(@Param("now") Instant now, Pageable pageable);

    @EntityGraph(attributePaths = {"invitedBy", "revokedBy", "assignedRoles"})
    Page<UserInvitation> findByStatusOrderByCreatedAtDesc(InvitationStatus status, Pageable pageable);
}
