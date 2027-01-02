package com.ownernote.auth.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestOperations;
import org.springframework.web.client.RestTemplate;

import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.time.Instant;

@Component
public class AppleClient {

    static final String ISSUER = "https://appleid.apple.com";

    private final String clientId;
    private final String clientSecret;
    private final JwtDecoder decoder;
    private final RestClient client;

    @Autowired
    public AppleClient(@Value("${ownernote.auth.apple.client-id:}") String clientId,
                       @Value("${ownernote.auth.apple.client-secret:}") String clientSecret) {
        this(clientId, clientSecret, decoder(new RestTemplate(requestFactory())),
                RestClient.builder().baseUrl(ISSUER).requestFactory(requestFactory()).build());
    }

    AppleClient(String clientId, String clientSecret, JwtDecoder decoder, RestClient client) {
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.decoder = decoder;
        this.client = client;
    }

    public void requireConfiguration() {
        if (!StringUtils.hasText(clientId) || !StringUtils.hasText(clientSecret)) {
            throw new AuthException(AuthError.AUTH_TEMPORARILY_UNAVAILABLE);
        }
    }

    public AppleIdentity verifyIdentity(String identityToken) {
        Jwt jwt = verify(identityToken);
        Object verified = jwt.getClaims().get("email_verified");
        String email = Boolean.TRUE.equals(verified) || "true".equals(verified) ? jwt.getClaimAsString("email") : null;
        return new AppleIdentity(jwt.getSubject(), jwt.getClaimAsString("nonce"), email);
    }

    public void verifyCode(String authorizationCode, AppleIdentity identity) {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "authorization_code");
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        form.add("code", authorizationCode);

        CodeResponse response;
        try {
            response = client.post().uri("/auth/token")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form).retrieve().body(CodeResponse.class);
        } catch (RestClientResponseException exception) {
            CodeResponse failure = null;
            try {
                failure = exception.getResponseBodyAs(CodeResponse.class);
            } catch (RestClientException | IllegalStateException ignored) {
                // Apple이 JSON 오류 형식을 보내지 않아도 공통 오류로 처리한다.
            }
            if (failure != null && "invalid_grant".equals(failure.error())) {
                throw new AuthException(AuthError.INVALID_PROVIDER_CREDENTIAL);
            }
            if (failure != null && "invalid_client".equals(failure.error())) {
                throw new AuthException(AuthError.AUTH_TEMPORARILY_UNAVAILABLE);
            }
            if (exception.getStatusCode().value() == 429) {
                HttpHeaders headers = exception.getResponseHeaders();
                String retryAfter = headers == null ? null : headers.getFirst(HttpHeaders.RETRY_AFTER);
                throw new AuthException(AuthError.RATE_LIMITED,
                        retryAfter != null && retryAfter.matches("[0-9]+") ? retryAfter : "30");
            }
            throw new AuthException(AuthError.SOCIAL_PROVIDER_ERROR);
        } catch (RestClientException exception) {
            throw unavailable(exception);
        }

        if (response == null || !StringUtils.hasText(response.identityToken())) {
            throw new AuthException(AuthError.SOCIAL_PROVIDER_ERROR);
        }
        Jwt jwt = verify(response.identityToken());
        String nonce = jwt.getClaimAsString("nonce");
        if (!identity.subject().equals(jwt.getSubject()) || (nonce != null && !nonce.equals(identity.nonce()))) {
            throw new AuthException(AuthError.INVALID_PROVIDER_CREDENTIAL);
        }
    }

    private Jwt verify(String identityToken) {
        Jwt jwt;
        try {
            jwt = decoder.decode(identityToken);
        } catch (BadJwtException exception) {
            throw new AuthException(AuthError.INVALID_PROVIDER_CREDENTIAL);
        } catch (JwtException exception) {
            throw unavailable(exception);
        }
        if (jwt.getAudience() == null || !jwt.getAudience().contains(clientId)
                || jwt.getExpiresAt() == null || !Instant.now().isBefore(jwt.getExpiresAt())
                || !StringUtils.hasText(jwt.getSubject()) || jwt.getSubject().length() > 255) {
            throw new AuthException(AuthError.INVALID_PROVIDER_CREDENTIAL);
        }
        return jwt;
    }

    private AuthException unavailable(RuntimeException exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof HttpTimeoutException) {
                return new AuthException(AuthError.SOCIAL_PROVIDER_TIMEOUT);
            }
        }
        return new AuthException(AuthError.SOCIAL_PROVIDER_ERROR);
    }

    static JwtDecoder decoder(RestOperations rest) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(ISSUER + "/auth/keys")
                .jwsAlgorithm(SignatureAlgorithm.RS256)
                .restOperations(rest)
                .build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
        return decoder;
    }

    private static JdkClientHttpRequestFactory requestFactory() {
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(3));
        return factory;
    }

    public record AppleIdentity(String subject, String nonce, String email) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record CodeResponse(@JsonProperty("id_token") String identityToken, String error) {
    }
}
