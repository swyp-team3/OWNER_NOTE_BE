package com.ownernote.estimate.controller.dto;

import java.util.List;

public record EstimatePreviewResponse(
        Long supplyAmount,
        Long vatAmount,
        Long totalAmount,
        Long depositAmount,
        List<EstimateItemResponse> items
) {
}
