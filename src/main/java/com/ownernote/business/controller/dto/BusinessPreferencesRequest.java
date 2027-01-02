package com.ownernote.business.controller.dto;

import com.ownernote.global.domain.VatType;


public record BusinessPreferencesRequest(VatType defaultVatType) {
}
