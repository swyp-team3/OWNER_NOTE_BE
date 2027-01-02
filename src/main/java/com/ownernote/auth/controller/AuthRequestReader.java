package com.ownernote.auth.controller;

import com.ownernote.auth.service.AuthError;
import com.ownernote.auth.service.AuthException;
import com.ownernote.common.controller.dto.FieldError;
import com.ownernote.common.controller.dto.FieldErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
class AuthRequestReader {

    private static final int MAX_REQUEST_BYTES = 64 * 1024;
    private static final Pattern TOKEN_PATTERN = Pattern.compile("\\S+");

    private final JsonMapper mapper;

    String readToken(HttpServletRequest request, String field, int maxLength) {
        JsonNode body = readObject(request);
        List<FieldError> errors = unknownFields(body, List.of(field), "");
        JsonNode value = body.path(field);
        FieldErrorCode error = validateToken(value, maxLength);
        if (error != null) {
            errors.add(new FieldError(field, error));
        }
        requireNoErrors(errors);
        return value.asString();
    }

    JsonNode readObject(HttpServletRequest request, List<String> allowedFields) {
        JsonNode body = readObject(request);
        checkFields(body, allowedFields, "");
        return body;
    }

    private JsonNode readObject(HttpServletRequest request) {
        requireJson(request.getContentType());
        JsonNode body = readBody(request);
        if (!body.isObject()) {
            throw invalidField("body", FieldErrorCode.INVALID_TYPE);
        }
        return body;
    }

    void checkFields(JsonNode body, List<String> allowedFields, String prefix) {
        requireNoErrors(unknownFields(body, allowedFields, prefix));
    }

    private List<FieldError> unknownFields(JsonNode body, List<String> allowedFields, String prefix) {
        return body.propertyNames().stream()
                .filter(name -> !allowedFields.contains(name))
                .sorted()
                .map(name -> new FieldError(prefix + name, FieldErrorCode.UNKNOWN_FIELD))
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private void requireNoErrors(List<FieldError> errors) {
        if (!errors.isEmpty()) {
            throw new AuthException(AuthError.VALIDATION_FAILED, errors);
        }
    }

    String token(JsonNode body, String field, int maxLength) {
        JsonNode token = body.path(field);
        FieldErrorCode tokenError = validateToken(token, maxLength);
        if (tokenError != null) {
            throw invalidField(field, tokenError);
        }
        return token.asString();
    }

    AuthException invalidField(String field, FieldErrorCode error) {
        return new AuthException(AuthError.VALIDATION_FAILED, List.of(new FieldError(field, error)));
    }

    private void requireJson(String contentType) {
        try {
            if (contentType != null && MediaType.APPLICATION_JSON.equalsTypeAndSubtype(MediaType.parseMediaType(contentType))) {
                return;
            }
        } catch (IllegalArgumentException exception) {
            throw new AuthException(AuthError.UNSUPPORTED_MEDIA_TYPE);
        }
        throw new AuthException(AuthError.UNSUPPORTED_MEDIA_TYPE);
    }

    private JsonNode readBody(HttpServletRequest request) {
        if (request.getContentLengthLong() > MAX_REQUEST_BYTES) {
            throw new AuthException(AuthError.REQUEST_TOO_LARGE);
        }
        try {
            byte[] bytes = request.getInputStream().readNBytes(MAX_REQUEST_BYTES + 1);
            if (bytes.length > MAX_REQUEST_BYTES) {
                throw new AuthException(AuthError.REQUEST_TOO_LARGE);
            }
            JsonNode body = mapper.reader()
                    .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                    .with(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY)
                    .readTree(bytes);
            if (body == null || body.isMissingNode()) {
                throw new AuthException(AuthError.INVALID_JSON);
            }
            return body;
        } catch (IOException | JacksonException exception) {
            throw new AuthException(AuthError.INVALID_JSON);
        }
    }

    private FieldErrorCode validateToken(JsonNode token, int maxLength) {
        if (token.isMissingNode() || token.isNull()) {
            return FieldErrorCode.REQUIRED;
        }
        if (!token.isString()) {
            return FieldErrorCode.INVALID_TYPE;
        }
        String value = token.asString();
        if (value.isBlank()) {
            return FieldErrorCode.BLANK;
        }
        if (value.length() > maxLength) {
            return FieldErrorCode.MAX_LENGTH_EXCEEDED;
        }
        if (!TOKEN_PATTERN.matcher(value).matches()) {
            return FieldErrorCode.INVALID_VALUE;
        }
        return null;
    }
}
