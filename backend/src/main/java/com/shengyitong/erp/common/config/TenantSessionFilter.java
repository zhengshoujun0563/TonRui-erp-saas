package com.shengyitong.erp.common.config;

import com.shengyitong.erp.common.context.TenantContext;
import com.shengyitong.erp.common.context.TenantContextHolder;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

public class TenantSessionFilter extends OncePerRequestFilter {

    public static final String SESSION_ISSUED_AT_KEY = "SET_SESSION_ISSUED_AT";

    private final SessionRevocationService revocationService;

    public TenantSessionFilter(SessionRevocationService revocationService) {
        this.revocationService = revocationService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            HttpSession session = request.getSession(false);
            if (session != null) {
                Object attr = session.getAttribute(TenantContextHolder.SESSION_ATTR_KEY);
                Long issuedAt = session.getAttribute(SESSION_ISSUED_AT_KEY) instanceof Long l ? l : 0L;
                if (attr instanceof TenantContext ctx) {
                    if (revocationService.isRevoked(ctx.memberId(), issuedAt)) {
                        session.invalidate();
                    } else {
                        TenantContextHolder.set(ctx);
                        List<SimpleGrantedAuthority> authorities = ctx.permCodes().stream()
                                .map(SimpleGrantedAuthority::new)
                                .toList();
                        UsernamePasswordAuthenticationToken auth =
                                new UsernamePasswordAuthenticationToken(ctx, null, authorities);
                        SecurityContextHolder.getContext().setAuthentication(auth);
                    }
                }
            }
            filterChain.doFilter(request, response);
        } finally {
            TenantContextHolder.clear();
            SecurityContextHolder.clearContext();
        }
    }
}
