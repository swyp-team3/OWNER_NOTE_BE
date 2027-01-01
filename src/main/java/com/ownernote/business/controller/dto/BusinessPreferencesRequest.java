package com.ownernote.business.controller.dto;

import com.ownernote.estimate.controller.dto.VatType;

public record BusinessPreferencesRequest(VatType defaultVatType) {
}
