package com.ownernote.deal.domain;

import java.security.SecureRandom;
import java.util.Base64;

/**
 * 고객 링크를 식별하는 값. 추측할 수 없도록 256비트 난수로 만든다.
 */
public record ShareToken(String value) {

    private static final int RANDOM_BYTES = 32;
    private static final SecureRandom RANDOM = new SecureRandom();

    public static ShareToken generate() {
        byte[] bytes = new byte[RANDOM_BYTES];
        RANDOM.nextBytes(bytes);
        return new ShareToken(Base64.getUrlEncoder().withoutPadding().encodeToString(bytes));
    }
}
