package com.ministry.api.modules.roles;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RoleRepository extends JpaRepository<Role, Long> {

    @EntityGraph(attributePaths = {"permissions"})
    Optional<Role> findWithPermissionsById(Long id);

    @EntityGraph(attributePaths = {"permissions"})
    Optional<Role> findByNameIgnoreCase(String name);

    @EntityGraph(attributePaths = {"permissions"})
    List<Role> findAllByOrderBySystemDescNameAsc();

    @EntityGraph(attributePaths = {"permissions"})
    List<Role> findAllByIdIn(Collection<Long> ids);

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);
}
