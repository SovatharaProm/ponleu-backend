package com.ponleu.security;

import com.ponleu.entity.UserAccount;
import com.ponleu.enums.Role;
import com.ponleu.exception.ErrorCode;
import com.ponleu.repository.UserRepository;
import com.ponleu.service.SessionService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpMethod;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

public class ActiveUserFilter extends OncePerRequestFilter {

    private static final String ME_PATH = "/api/v1/auth/me";
    private static final String CHANGE_PASSWORD_PATH = "/api/v1/auth/password";

    private final UserRepository users;
    private final SessionService sessions;
    private final SecurityErrorWriter errors;

    public ActiveUserFilter(UserRepository users, SessionService sessions, SecurityErrorWriter errors) {
        this.users = users;
        this.sessions = sessions;
        this.errors = errors;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken authentication) {
            Optional<UserAccount> account = activeAccount(authentication.getToken());
            if (account.isEmpty()) {
                SecurityContextHolder.clearContext();
                errors.write(response, ErrorCode.UNAUTHENTICATED);
                return;
            }
            UserAccount user = account.get();
            if (user.hasTemporaryPassword() && !allowedWithTemporaryPassword(request)) {
                errors.write(response, ErrorCode.PASSWORD_CHANGE_REQUIRED);
                return;
            }
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(new JwtAuthenticationToken(authentication.getToken(), authorities(user.getRole()), authentication.getName()));
            SecurityContextHolder.setContext(context);
            request.setAttribute(CurrentUser.REQUEST_ATTRIBUTE, CurrentUser.of(user));
        }
        chain.doFilter(request, response);
    }

    private static boolean allowedWithTemporaryPassword(HttpServletRequest request) {
        String path = request.getRequestURI();
        return HttpMethod.GET.matches(request.getMethod()) && path.equals(ME_PATH)
                || HttpMethod.POST.matches(request.getMethod()) && path.equals(CHANGE_PASSWORD_PATH);
    }

    private Optional<UserAccount> activeAccount(Jwt jwt) {
        String sessionId = jwt.getClaimAsString(TokenService.SESSION_CLAIM);
        Long userId = Long.valueOf(jwt.getSubject());
        if (sessionId == null || !sessions.isActive(Long.valueOf(sessionId), userId)) {
            return Optional.empty();
        }
        return users.findById(userId).filter(UserAccount::isActive);
    }

    private static List<GrantedAuthority> authorities(Role role) {
        return role.permissions().stream()
                .<GrantedAuthority>map(permission -> new SimpleGrantedAuthority(permission.name()))
                .toList();
    }
}
