package com.ownernote.auth.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

@Component
public class RefreshRateLimiter {

    private static final Duration WINDOW = Duration.ofSeconds(30);
    private static final int MAX_TRACKED_ADDRESSES = 10_000;

    private final Clock clock;
    private final int maxRequests;
    private final Map<String, Integer> requests = new HashMap<>();
    private long window = Long.MIN_VALUE;

    public RefreshRateLimiter(Clock clock, @Value("${ownernote.auth.refresh.max-requests:60}") int maxRequests) {
        if (maxRequests < 1) {
            throw new IllegalArgumentException("토큰 갱신 요청 한도는 1 이상이어야 합니다.");
        }
        this.clock = clock;
        this.maxRequests = maxRequests;
    }

    public synchronized void check(String clientAddress) {
        long seconds = clock.instant().getEpochSecond();
        long currentWindow = Math.floorDiv(seconds, WINDOW.toSeconds());
        if (currentWindow > window) {
            window = currentWindow;
            requests.clear();
        }
        int count = requests.getOrDefault(clientAddress, 0);
        if (count >= maxRequests || (count == 0 && requests.size() >= MAX_TRACKED_ADDRESSES)) {
            long retryAfter = Math.max(1, (window + 1) * WINDOW.toSeconds() - seconds);
            throw new AuthException(AuthError.RATE_LIMITED, Long.toString(retryAfter));
        }
        requests.put(clientAddress, count + 1);
    }
}
