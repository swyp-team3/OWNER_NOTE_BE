package com.ownernote.global.http;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ShareUrlFactoryTest {

    @ParameterizedTest
    @ValueSource(strings = {"https://example.com/shared", "https://example.com/shared/"})
    @DisplayName("설정한 주소 끝에 공유 토큰을 붙인다")
    void appendsToken(String baseUrl) {
        assertThat(new ShareUrlFactory(baseUrl).create("token")).isEqualTo("https://example.com/shared/token");
    }

    @Test
    @DisplayName("주소를 설정하지 않았으면 링크를 만들지 않는다")
    void rejectsMissingBaseUrl() {
        ShareUrlFactory factory = new ShareUrlFactory("");

        assertThatThrownBy(() -> factory.create("token")).isInstanceOf(IllegalStateException.class);
    }
}
