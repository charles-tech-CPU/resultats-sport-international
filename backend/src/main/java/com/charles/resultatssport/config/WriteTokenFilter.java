package com.charles.resultatssport.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Ecritures (POST, PUT, DELETE) reservees a qui connait le jeton API_WRITE_TOKEN, envoye dans l'en-tete
 * X-Api-Token : la veille sportive l'a, le frontend (lecture seule) non. Sans jeton configure, les ecritures
 * restent ouvertes (reseau local) et un avertissement est journalise au demarrage.
 */
@Component
public class WriteTokenFilter extends OncePerRequestFilter {

    static final String HEADER = "X-Api-Token";

    private final byte[] token;

    public WriteTokenFilter(@Value("${app.write-token:}") String token) {
        this.token = token == null || token.isBlank() ? null : token.trim().getBytes(StandardCharsets.UTF_8);
        if (this.token == null) {
            logger.warn("API_WRITE_TOKEN absent : n'importe qui sur le reseau peut ecrire des resultats");
        }
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String method = request.getMethod();
        return token == null
                || !request.getRequestURI().startsWith("/api/")
                || "GET".equals(method)
                || "HEAD".equals(method)
                || "OPTIONS".equals(method);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String given = request.getHeader(HEADER);
        if (given != null && MessageDigest.isEqual(token, given.trim().getBytes(StandardCharsets.UTF_8))) {
            chain.doFilter(request, response);
            return;
        }
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"error\":\"Jeton d'ecriture absent ou faux (en-tete " + HEADER + ").\"}");
    }
}
