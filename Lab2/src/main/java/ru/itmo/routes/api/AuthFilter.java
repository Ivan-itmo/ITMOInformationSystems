package ru.itmo.routes.api;

import jakarta.annotation.Priority;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import jakarta.ws.rs.ext.Provider;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.Principal;
import java.util.Base64;

@Provider
@Priority(Priorities.AUTHENTICATION)
public class AuthFilter implements ContainerRequestFilter {
    @Override public void filter(ContainerRequestContext request) {
        String header = request.getHeaderString("Authorization");
        String username = null, password = null;
        try {
            if (header != null && header.startsWith("Basic ")) {
                String decoded = new String(Base64.getDecoder().decode(header.substring(6)), StandardCharsets.UTF_8);
                int colon = decoded.indexOf(':');
                if (colon >= 0) { username = decoded.substring(0, colon); password = decoded.substring(colon + 1); }
            }
        } catch (IllegalArgumentException ignored) { }
        String expected = "admin".equals(username) ? System.getenv("ROUTES_ADMIN_PASSWORD")
                : "user".equals(username) ? System.getenv("ROUTES_USER_PASSWORD") : null;
        if (expected == null || expected.isBlank() || password == null || !MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), password.getBytes(StandardCharsets.UTF_8))) {
            request.abortWith(Response.status(401).header("WWW-Authenticate", "Basic realm=\"Routes\", charset=\"UTF-8\"").build());
            return;
        }
        final String authenticated = username;
        final boolean secure = request.getSecurityContext().isSecure();
        request.setSecurityContext(new SecurityContext() {
            public Principal getUserPrincipal() { return () -> authenticated; }
            public boolean isUserInRole(String role) { return "admin".equals(authenticated) && "ADMIN".equals(role); }
            public boolean isSecure() { return secure; }
            public String getAuthenticationScheme() { return "Basic"; }
        });
    }
}
