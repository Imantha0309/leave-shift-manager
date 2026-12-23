package com.example.leaveflow.auth;

import java.util.List;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import com.example.leaveflow.user.User;
import com.example.leaveflow.user.UserRepository;

/**
 * Loads the user from the database on every request, so a disabled account or
 * a changed role takes effect immediately.
 */
@Component
public class JwtUserAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final UserRepository users;

    public JwtUserAuthenticationConverter(UserRepository users) {
        this.users = users;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Long id;
        try {
            id = Long.valueOf(jwt.getSubject());
        } catch (NumberFormatException ex) {
            throw new BadCredentialsException("Invalid token subject");
        }
        User user = users.findById(id)
                .orElseThrow(() -> new BadCredentialsException("Unknown user"));
        if (!user.isActive()) {
            throw new DisabledException("Account is disabled");
        }
        UserPrincipal principal = new UserPrincipal(user.getId(), user.getEmail(), user.getRole());
        return new UsernamePasswordAuthenticationToken(
                principal,
                jwt,
                List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())));
    }
}
