package com.siide.linkup.core.security;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Single source of truth for reading roles out of a JWT. The claim location is
 * configurable via {@link JwtProperties#roleClaim()} (dot-path, default
 * {@code realm_access.roles}) so authorization ({@link JwtAuthConverter}) and user
 * provisioning always resolve the same roles even when the claim path is customised.
 */
@Component
public class JwtRoleExtractor {

    private final JwtProperties properties;

    public JwtRoleExtractor(JwtProperties properties) {
        this.properties = properties;
    }

    /** Roles found at the configured claim path; empty set when the path is absent or malformed. */
    public Set<String> extractRoles(Jwt jwt) {
        String[] path = properties.roleClaim().split("\\.");
        Object current = jwt.getClaims();
        for (String segment : path) {
            if (!(current instanceof Map<?, ?> map)) {
                return Collections.emptySet();
            }
            current = map.get(segment);
            if (current == null) {
                return Collections.emptySet();
            }
        }
        if (current instanceof Collection<?> collection) {
            return collection.stream()
                    .filter(String.class::isInstance)
                    .map(String.class::cast)
                    .filter(s -> !s.isBlank())
                    .collect(Collectors.toUnmodifiableSet());
        }
        if (current instanceof String single && !single.isBlank()) {
            return Set.of(single);
        }
        return Collections.emptySet();
    }
}
