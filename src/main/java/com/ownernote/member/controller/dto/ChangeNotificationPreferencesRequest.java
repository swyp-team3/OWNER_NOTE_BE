package com.ownernote.member.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 생략 가능한 필드: estimateNotificationsEnabled, paymentDueNotificationsEnabled
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ChangeNotificationPreferencesRequest(
        Boolean estimateNotificationsEnabled,
        Boolean paymentDueNotificationsEnabled
) {
}
