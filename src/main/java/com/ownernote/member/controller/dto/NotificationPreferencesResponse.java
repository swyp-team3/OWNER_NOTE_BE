package com.ownernote.member.controller.dto;

public record NotificationPreferencesResponse(
        Boolean estimateNotificationsEnabled,
        Boolean paymentDueNotificationsEnabled
) {
}
