package com.ministry.api.modules.roles;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PermissionRepository extends JpaRepository<Permission, Long> {
    Optional<Permission> findByCode(PermissionCode code);
    List<Permission> findAllByOrderByCodeAsc();
    List<Permission> findByCodeIn(Collection<PermissionCode> codes);
}
