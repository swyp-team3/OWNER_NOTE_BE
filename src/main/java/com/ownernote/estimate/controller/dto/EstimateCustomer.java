package com.ownernote.estimate.controller.dto;

/**
 * 키를 포함하고 값이 없을 때 null로 보내는 필드: name, phone
 */
public record EstimateCustomer(
        String name,
        String phone
) {
}
