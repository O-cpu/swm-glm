package com.muster.mieterstrom.shared;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.net.URI;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ProblemPayload(
        URI type,
        String title,
        int status,
        String detail,
        ApiErrorCode code,
        String instance,
        List<FieldViolation> errors) {

    public static ProblemPayload fromException(ApiProblemException ex, String instance) {
        List<FieldViolation> errors = ex.getErrors().isEmpty() ? null : ex.getErrors();
        return new ProblemPayload(
                ex.getType(), ex.getTitle(), ex.getStatus(), ex.getMessage(), ex.getCode(), instance, errors);
    }
}
