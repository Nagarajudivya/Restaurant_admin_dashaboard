package com.restaurantqr.security;

import com.restaurantqr.user.entity.RoleCode;
import com.restaurantqr.user.entity.User;
import com.restaurantqr.user.repository.UserRepository;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

/** Runs after the JWT signature and expiry are verified. Loads the user so disabled accounts stop at once. */
@RequiredArgsConstructor
class JwtUserConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    static final String FULL_ACCESS = "FULL_ACCESS";

    private final UserRepository users;

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        User user = users.findWithPlatformRoleById(Long.valueOf(jwt.getSubject()))
                .filter(User::isActive)
                .orElseThrow(() -> new DisabledException("Account is not active"));
        RoleCode platformRole = user.platformRoleCode();
        List<SimpleGrantedAuthority> authorities = new ArrayList<>();
        // Someone with a temporary password can do nothing except replace it.
        if (!user.isMustChangePassword()) {
            authorities.add(new SimpleGrantedAuthority(FULL_ACCESS));
            if (platformRole != null) {
                authorities.add(new SimpleGrantedAuthority("ROLE_" + platformRole.name()));
            }
        }
        return UsernamePasswordAuthenticationToken.authenticated(
                new CurrentUser(user.getId(), platformRole), null, authorities);
    }
}
