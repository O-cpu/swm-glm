package com.muster.mieterstrom.shared;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class ProblemResponseWriter {

    private final ObjectMapper objectMapper;

    public ProblemResponseWriter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public void write(HttpServletRequest request, HttpServletResponse response, ApiProblemException problem)
            throws IOException {
        response.setStatus(problem.getStatus());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        if (problem.getRetryAfterSeconds() != null) {
            response.setHeader("Retry-After", String.valueOf(problem.getRetryAfterSeconds()));
        }
        ProblemPayload payload = ProblemPayload.fromException(problem, request.getRequestURI());
        objectMapper.writeValue(response.getOutputStream(), payload);
    }
}
