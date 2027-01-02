package com.ownernote.auth.controller;

import com.ownernote.auth.controller.dto.AppleChallenge;
import com.ownernote.auth.controller.dto.AppleFullName;
import com.ownernote.auth.controller.dto.AppleLoginRequest;
import com.ownernote.auth.controller.dto.SocialLoginResult;
import com.ownernote.auth.service.AppleLoginService;
import com.ownernote.common.controller.dto.FieldErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

import java.util.List;

@RestController
@RequestMapping("/api/v1/auth/social/apple")
@Profile("!local")
@RequiredArgsConstructor
public class AppleLoginController {

    private final AppleLoginService loginService;
    private final AuthRequestReader requests;

    @PostMapping(path = "/challenges", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AppleChallenge> start(HttpServletRequest request) {
        requests.readObject(request, List.of());
        return ResponseEntity.ok().body(loginService.start());
    }

    @PostMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SocialLoginResult> login(HttpServletRequest request) {
        JsonNode body = requests.readObject(request, List.of("challengeId", "identityToken", "authorizationCode", "fullName"));
        AppleLoginRequest login = new AppleLoginRequest(
                requests.token(body, "challengeId", 128),
                requests.token(body, "identityToken", 8192),
                requests.token(body, "authorizationCode", 4096),
                fullName(body.path("fullName")));
        return ResponseEntity.ok().body(loginService.login(login));
    }

    private AppleFullName fullName(JsonNode name) {
        if (name.isMissingNode()) {
            return null;
        }
        if (!name.isObject()) {
            throw requests.invalidField("fullName", FieldErrorCode.INVALID_TYPE);
        }
        requests.checkFields(name, List.of("familyName", "givenName"), "fullName.");
        if (name.isEmpty()) {
            throw requests.invalidField("fullName", FieldErrorCode.INVALID_VALUE);
        }
        return new AppleFullName(namePart(name, "familyName"), namePart(name, "givenName"));
    }

    private String namePart(JsonNode name, String field) {
        JsonNode value = name.path(field);
        if (value.isMissingNode()) {
            return null;
        }
        String path = "fullName." + field;
        if (!value.isString()) {
            throw requests.invalidField(path, FieldErrorCode.INVALID_TYPE);
        }
        String part = value.asString();
        if (part.isBlank()) {
            throw requests.invalidField(path, FieldErrorCode.BLANK);
        }
        if (part.codePointCount(0, part.length()) > 50) {
            throw requests.invalidField(path, FieldErrorCode.MAX_LENGTH_EXCEEDED);
        }
        return part;
    }
}
