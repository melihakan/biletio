package com.melih.biletio.observability;

import java.io.IOException;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.Set;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.filter.OncePerRequestFilter;

class CorrelationFilter extends OncePerRequestFilter {

    private static final Logger logger = LoggerFactory.getLogger(CorrelationFilter.class);

    private final LogContext logContext;

    CorrelationFilter(LogContext logContext) {
        this.logContext = logContext;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String id = logContext.normalize(request.getHeader(LogContext.CORRELATION_HEADER));
        try (LogContext.Scope context = logContext.open(id, null, null)) {
            response.setHeader(LogContext.CORRELATION_HEADER, id);
            long started = System.nanoTime();
            logger.info("HTTP request started method={} path={}", request.getMethod(), request.getRequestURI());
            try {
                chain.doFilter(new CorrelationRequest(request, id), response);
                logger.info("HTTP request completed method={} path={} status={} durationMs={}",
                        request.getMethod(), request.getRequestURI(), response.getStatus(),
                        (System.nanoTime() - started) / 1_000_000);
            } catch (ServletException | IOException | RuntimeException ex) {
                logger.error("Exception occurred.", ex);
                throw ex;
            }
        }
    }

    private static class CorrelationRequest extends HttpServletRequestWrapper {

        private final String correlationId;

        CorrelationRequest(HttpServletRequest request, String correlationId) {
            super(request);
            this.correlationId = correlationId;
        }

        @Override
        public String getHeader(String name) {
            return LogContext.CORRELATION_HEADER.equalsIgnoreCase(name) ? correlationId : super.getHeader(name);
        }

        @Override
        public Enumeration<String> getHeaders(String name) {
            return LogContext.CORRELATION_HEADER.equalsIgnoreCase(name)
                    ? Collections.enumeration(Collections.singleton(correlationId)) : super.getHeaders(name);
        }

        @Override
        public Enumeration<String> getHeaderNames() {
            Set<String> names = new LinkedHashSet<>(Collections.list(super.getHeaderNames()));
            names.removeIf(name -> LogContext.CORRELATION_HEADER.equalsIgnoreCase(name));
            names.add(LogContext.CORRELATION_HEADER);
            return Collections.enumeration(names);
        }
    }
}
