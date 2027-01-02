package com.ownernote.global.http;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 고객에게 보낼 공유 링크를 만든다. 앞부분 주소는 {@code ownernote.share.base-url}로 정한다.
 */
@Component
public class ShareUrlFactory {

    private final String baseUrl;

    public ShareUrlFactory(@Value("${ownernote.share.base-url:}") String baseUrl) {
        this.baseUrl = baseUrl.strip();
    }

    public String create(String shareToken) {
        if (baseUrl.isEmpty()) {
            // 열리지 않는 링크를 고객에게 보내지 않도록 주소를 정하기 전에는 발송을 막는다.
            throw new IllegalStateException("고객 공유 링크 주소(ownernote.share.base-url)가 설정되지 않았습니다.");
        }
        return (baseUrl.endsWith("/") ? baseUrl : baseUrl + "/") + shareToken;
    }
}
