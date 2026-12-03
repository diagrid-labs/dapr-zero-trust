package io.diagrid.dapr;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Records the raw JSON bodies of the CloudEvents that Dapr delivers to POST /events. */
@Component
public class RawEventsFilter extends OncePerRequestFilter {

    private final List<String> bodies = new CopyOnWriteArrayList<>();

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!"POST".equals(request.getMethod()) || !"/events".equals(request.getRequestURI())) {
            chain.doFilter(request, response);
            return;
        }
        ContentCachingRequestWrapper wrapper = new ContentCachingRequestWrapper(request, 1_048_576);
        try {
            chain.doFilter(wrapper, response);
        } finally {
            bodies.add(new String(wrapper.getContentAsByteArray(), StandardCharsets.UTF_8));
        }
    }

    public List<String> getBodies() {
        return bodies;
    }
}
