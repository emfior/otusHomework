package ru.otus.msa.user.adapter.in.http;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.spi.LoggingEventBuilder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Slf4j
@Component
class RequestLoggingFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        requestEvent(log.atInfo(), request, "http_request").log("Incoming HTTP request");

        try {
            chain.doFilter(request, response);
        } catch (ServletException | IOException | RuntimeException exception) {
            requestEvent(log.atError(), request, "http_request_failed")
                    .setCause(exception)
                    .log("HTTP request failed");
            throw exception;
        }

        int status = response.getStatus();
        if (status == HttpServletResponse.SC_BAD_REQUEST) {
            requestEvent(log.atWarn(), request, "http_request_invalid")
                    .addKeyValue("http_status", status)
                    .log("Invalid HTTP request");
        } else if (status >= HttpServletResponse.SC_INTERNAL_SERVER_ERROR) {
            requestEvent(log.atError(), request, "http_request_failed")
                    .addKeyValue("http_status", status)
                    .log("HTTP request failed");
        }
    }

    private LoggingEventBuilder requestEvent(LoggingEventBuilder event, HttpServletRequest request, String eventName) {
        return event.addKeyValue("event", eventName)
                .addKeyValue("http_method", request.getMethod())
                .addKeyValue("http_path", request.getRequestURI())
                .addKeyValue("client_ip", request.getRemoteAddr());
    }
}
