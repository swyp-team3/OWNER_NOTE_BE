package com.ownernote.auth.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import java.time.Duration;

@Component
public class KakaoClient {

    private static final String BASE_URL = "https://kapi.kakao.com";
    private static final String TOKEN_INFO_PATH = "/v1/user/access_token_info";
    private static final String USER_INFO_PATH = "/v2/user/me";

    private final RestClient client;
    private final Long appId;

    @Autowired
    public KakaoClient(@Value("${ownernote.auth.kakao.app-id:0}") Long appId) {
        this(appId, createClient());
    }

    KakaoClient(Long appId, RestClient client) {
        this.appId = appId;
        this.client = client;
    }

    public KakaoUser verify(String accessToken) {
        if (appId <= 0) {
            throw new AuthException(AuthError.AUTH_TEMPORARILY_UNAVAILABLE);
        }

        TokenInfo token = get(TOKEN_INFO_PATH, accessToken, TokenInfo.class);
        if (token.appId() == null || token.id() == null || token.expiresIn() == null) {
            throw new AuthException(AuthError.SOCIAL_PROVIDER_ERROR);
        }
        if (!appId.equals(token.appId()) || token.id() <= 0 || token.expiresIn() <= 0) {
            throw new AuthException(AuthError.INVALID_PROVIDER_CREDENTIAL);
        }

        UserInfo user = get(USER_INFO_PATH, accessToken, UserInfo.class);
        if (user.id() == null) {
            throw new AuthException(AuthError.SOCIAL_PROVIDER_ERROR);
        }
        if (!token.id().equals(user.id())) {
            throw new AuthException(AuthError.INVALID_PROVIDER_CREDENTIAL);
        }

        Account account = user.account();
        if (account == null) {
            return new KakaoUser(token.id().toString(), null, null);
        }

        String nickname = account.profile() == null ? null : account.profile().nickname();
        String email = Boolean.TRUE.equals(account.emailVerified()) && Boolean.TRUE.equals(account.emailValid())
                ? account.email() : null;
        return new KakaoUser(token.id().toString(), nickname, email);
    }

    private <T> T get(String path, String token, Class<T> responseType) {
        try {
            T body = client.get()
                    .uri(path)
                    .headers(headers -> headers.setBearerAuth(token))
                    .retrieve()
                    .body(responseType);
            if (body == null) {
                throw new AuthException(AuthError.SOCIAL_PROVIDER_ERROR);
            }
            return body;
        } catch (ResourceAccessException exception) {
            if (exception.getCause() instanceof HttpTimeoutException) {
                throw new AuthException(AuthError.SOCIAL_PROVIDER_TIMEOUT);
            }
            throw new AuthException(AuthError.SOCIAL_PROVIDER_ERROR);
        } catch (RestClientResponseException exception) {
            int status = exception.getStatusCode().value();
            if (status == 401 || status == 403) {
                throw new AuthException(AuthError.INVALID_PROVIDER_CREDENTIAL);
            }
            if (status == 429) {
                HttpHeaders headers = exception.getResponseHeaders();
                String retryAfter = headers == null ? null : headers.getFirst(HttpHeaders.RETRY_AFTER);
                throw new AuthException(AuthError.RATE_LIMITED,
                        retryAfter != null && retryAfter.matches("[0-9]+") ? retryAfter : "30");
            }
            throw new AuthException(AuthError.SOCIAL_PROVIDER_ERROR);
        } catch (RestClientException exception) {
            throw new AuthException(AuthError.SOCIAL_PROVIDER_ERROR);
        }
    }

    private static RestClient createClient() {
        HttpClient http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(3));
        return RestClient.builder().baseUrl(BASE_URL).requestFactory(factory).build();
    }

    public record KakaoUser(String socialUserId, String name, String email) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record TokenInfo(Long id, @JsonProperty("app_id") Long appId,
                             @JsonProperty("expires_in") Integer expiresIn) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record UserInfo(Long id, @JsonProperty("kakao_account") Account account) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Account(ProfileInfo profile, String email, @JsonProperty("is_email_verified") Boolean emailVerified,
                           @JsonProperty("is_email_valid") Boolean emailValid) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ProfileInfo(String nickname) {
    }
}
