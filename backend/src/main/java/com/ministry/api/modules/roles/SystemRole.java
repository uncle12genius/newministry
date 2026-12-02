package com.ministry.api.modules.roles;

import java.util.Set;

public final class SystemRole {

    public static final String SUPER_ADMIN = "SUPER_ADMIN";
    public static final String ADMIN = "ADMIN";
    public static final String CONTENT_MANAGER = "CONTENT_MANAGER";
    public static final String BOOKSTORE_MANAGER = "BOOKSTORE_MANAGER";

    public static final Set<String> DEFAULT_SYSTEM_ROLES = Set.of(
            SUPER_ADMIN,
            ADMIN,
            CONTENT_MANAGER,
            BOOKSTORE_MANAGER
    );

    public static final Set<PermissionCode> SUPER_ADMIN_ONLY_PERMISSIONS = Set.of(
            PermissionCode.USER_VIEW,
            PermissionCode.USER_INVITE,
            PermissionCode.USER_UPDATE,
            PermissionCode.USER_SUSPEND,
            PermissionCode.USER_DELETE,
            PermissionCode.ROLE_VIEW,
            PermissionCode.ROLE_CREATE,
            PermissionCode.ROLE_UPDATE,
            PermissionCode.ROLE_DELETE
    );

    private SystemRole() {}
}
