package com.ownernote.estimate.controller.dto;

/**
 * 음성은 VOICE_TRANSCRIPT, 붙여넣기는 PASTED_MESSAGE를 사용합니다.
 */
public record EstimateParseRequest(
        EstimateSource source,
        String text
) {
}
