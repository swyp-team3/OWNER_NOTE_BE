package com.ownernote.estimate.controller.dto;

import com.ownernote.estimate.domain.EstimateAmounts;
import com.ownernote.estimate.domain.EstimateItem;

import java.util.List;

public record EstimatePreviewResponse(
        Long supplyAmount,
        Long vatAmount,
        Long totalAmount,
        Long depositAmount,
        List<EstimateItemResponse> items
) {

    public static EstimatePreviewResponse of(EstimateAmounts amounts, List<EstimateItem> items) {
        return new EstimatePreviewResponse(
                amounts.supplyAmount().amount(),
                amounts.vatAmount().amount(),
                amounts.totalAmount().amount(),
                amounts.depositAmount().amount(),
                items.stream().map(EstimateItemResponse::from).toList()
        );
    }
}
