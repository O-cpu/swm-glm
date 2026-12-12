package com.muster.mieterstrom.shared;

import java.net.URI;
import java.util.List;

public class ApiProblemException extends RuntimeException {

    private static final String PROBLEM_TYPE_PREFIX = "https://mieterstrom.example/problems/";

    private final int status;
    private final URI type;
    private final String title;
    private final ApiErrorCode code;
    private final List<FieldViolation> errors;
    private final Long retryAfterSeconds;

    public ApiProblemException(
            int status,
            String typeSlug,
            String title,
            String detail,
            ApiErrorCode code,
            List<FieldViolation> errors,
            Long retryAfterSeconds) {
        super(detail);
        this.status = status;
        this.type = URI.create(PROBLEM_TYPE_PREFIX + typeSlug);
        this.title = title;
        this.code = code;
        this.errors = errors == null ? List.of() : List.copyOf(errors);
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public static ApiProblemException badRequest(String detail) {
        return new ApiProblemException(400, "bad-request", "Bad request", detail, ApiErrorCode.BAD_REQUEST, null, null);
    }

    public static ApiProblemException invalidCredentials(String detail) {
        return new ApiProblemException(
                401,
                "invalid-credentials",
                "Invalid credentials",
                detail,
                ApiErrorCode.INVALID_CREDENTIALS,
                null,
                null);
    }

    public static ApiProblemException invalidCredentials(String detail, List<FieldViolation> errors) {
        return new ApiProblemException(
                401,
                "invalid-credentials",
                "Invalid credentials",
                detail,
                ApiErrorCode.INVALID_CREDENTIALS,
                errors,
                null);
    }

    public static ApiProblemException unauthenticated(String detail) {
        return new ApiProblemException(
                401, "unauthenticated", "Unauthenticated", detail, ApiErrorCode.UNAUTHENTICATED, null, null);
    }

    public static ApiProblemException demoReadOnly() {
        return new ApiProblemException(
                403,
                "demo-read-only",
                "Demo read only",
                "This demo checks the request and does not save it.",
                ApiErrorCode.DEMO_READ_ONLY,
                null,
                null);
    }

    public static ApiProblemException notFound(String detail) {
        return new ApiProblemException(404, "not-found", "Not found", detail, ApiErrorCode.NOT_FOUND, null, null);
    }

    public static ApiProblemException validation(List<FieldViolation> errors) {
        return new ApiProblemException(
                422, "validation", "Validation failed", null, ApiErrorCode.VALIDATION_ERROR, errors, null);
    }

    public static ApiProblemException rateLimited(long retryAfterSeconds) {
        return new ApiProblemException(
                429,
                "rate-limited",
                "Too many requests",
                "Rate limit exceeded. Please try again later.",
                ApiErrorCode.RATE_LIMITED,
                null,
                Math.max(1L, retryAfterSeconds));
    }

    public int getStatus() {
        return status;
    }

    public URI getType() {
        return type;
    }

    public String getTitle() {
        return title;
    }

    public ApiErrorCode getCode() {
        return code;
    }

    public List<FieldViolation> getErrors() {
        return errors;
    }

    public Long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
