package com.shopmcp.user.support;

import com.shopmcp.user.config.PermissionCatalogProperties;
import com.shopmcp.user.config.PermissionCatalogProperties.PermissionDefinition;
import java.util.List;

public final class PermissionCatalogs {

    public static final PermissionCatalogProperties CATALOG = new PermissionCatalogProperties(List.of(
            new PermissionDefinition("users:read", "View users and their details"),
            new PermissionDefinition("users:manage", "Enable / disable user accounts"),
            new PermissionDefinition("vendors:read", "View vendor applications and profiles"),
            new PermissionDefinition("vendors:manage", "Approve, reject, suspend, reactivate vendors"),
            new PermissionDefinition("categories:manage", "Create, update, delete categories"),
            new PermissionDefinition("products:read", "View all products, any status"),
            new PermissionDefinition("products:moderate", "Activate / deactivate any product"),
            new PermissionDefinition("inventory:read", "View all inventory and stock movements"),
            new PermissionDefinition("orders:read", "View all orders"),
            new PermissionDefinition("orders:manage", "Mark delivered, cancel any order"),
            new PermissionDefinition("payments:read", "View all payments"),
            new PermissionDefinition("reviews:moderate", "Hide or show any product review"),
            new PermissionDefinition("coupons:manage", "Create and manage coupons"),
            new PermissionDefinition("support:manage", "Read, answer and close customer queries"),
            new PermissionDefinition("payouts:read", "View vendor balances and payouts"),
            new PermissionDefinition("payouts:manage", "Record vendor payouts")));
    public static final List<String> IDS = CATALOG.ids();

    private PermissionCatalogs() {
    }
}
