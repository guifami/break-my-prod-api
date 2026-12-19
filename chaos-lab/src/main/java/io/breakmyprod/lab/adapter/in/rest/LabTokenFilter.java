package io.breakmyprod.lab.adapter.in.rest;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Optional;
import org.springframework.web.filter.OncePerRequestFilter;

/** Only the agent service may break or repair the shop. */
public class LabTokenFilter extends OncePerRequestFilter {

    static final String HEADER = "X-Lab-Token";

    private final byte[] expected;

    public LabTokenFilter(String token) {
        this.expected = token.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        byte[] received = Optional.ofNullable(request.getHeader(HEADER)).orElse("").getBytes(StandardCharsets.UTF_8);
        if (MessageDigest.isEqual(expected, received)) {
            chain.doFilter(request, response);
        } else {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
        }
    }
}
