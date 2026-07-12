package com.siide.linkup.core.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.stream.Collectors;

/**
 * Converts a Keycloak {@link Jwt} into a {@link JwtAuthenticationToken} where each role
 * resolved by {@link JwtRoleExtractor} becomes a {@code ROLE_<NAME>} authority.
 * The {@code sub} claim is used as the principal name so downstream code can rely on a
 * stable Keycloak user id.
 */
@Component
public class JwtAuthConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private static final String ROLE_PREFIX = "ROLE_";

    private final JwtRoleExtractor roleExtractor;

    public JwtAuthConverter(JwtRoleExtractor roleExtractor) {
        this.roleExtractor = roleExtractor;
    }

    @Override
    public JwtAuthenticationToken convert(Jwt jwt) {
        Collection<GrantedAuthority> authorities = roleExtractor.extractRoles(jwt).stream()
                .map(role -> new SimpleGrantedAuthority(ROLE_PREFIX + role.toUpperCase()))
                .collect(Collectors.toUnmodifiableSet());
        return new JwtAuthenticationToken(jwt, authorities, jwt.getSubject());
    }
}
