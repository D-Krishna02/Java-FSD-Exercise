package com.example.approval.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Spring Security creates the CSRF token lazily. Reading it here forces the
 * XSRF-TOKEN cookie to be written on every response (including GET requests and
 * the Swagger UI page), so the client always has a token to copy into X-XSRF-TOKEN.
 * Not a @Component: it is added to the security chain in SecurityConfig.
 */
public class CsrfCookieFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        CsrfToken csrfToken = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        if (csrfToken != null) {
            csrfToken.getToken(); // loads the token -> CookieCsrfTokenRepository writes the cookie
        }
        chain.doFilter(request, response);
    }
}
