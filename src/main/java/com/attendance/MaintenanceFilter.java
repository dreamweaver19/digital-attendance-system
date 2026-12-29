package com.attendance;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
@Order(Integer.MIN_VALUE)
@ConditionalOnProperty(name = "attendiq.maintenance", havingValue = "true")
class MaintenanceFilter implements Filter {
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (((HttpServletRequest) request).getRequestURI().startsWith("/actuator/health")) {
            chain.doFilter(request, response);
            return;
        }
        var http = (HttpServletResponse) response;
        http.setStatus(503);
        http.setHeader("Retry-After", "120");
        http.setContentType("application/json");
        http.getWriter().write("{\"message\":\"Database maintenance in progress. Please retry shortly.\"}");
    }
}
