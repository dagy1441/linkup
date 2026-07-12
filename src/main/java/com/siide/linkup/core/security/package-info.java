/**
 * Cross-module security support: JWT role extraction shared between the resource-server
 * authorization layer ({@link JwtAuthConverter}) and feature modules that need the same
 * role view (e.g. user provisioning in {@code feature.auth}).
 */
@org.springframework.modulith.NamedInterface("security")
package com.siide.linkup.core.security;
