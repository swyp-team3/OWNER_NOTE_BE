package com.ownernote.estimate.service;

import com.ownernote.estimate.controller.dto.EstimateItemRequest;
import com.ownernote.estimate.controller.dto.EstimatePreviewRequest;
import com.ownernote.estimate.controller.dto.EstimatePreviewResponse;
import com.ownernote.estimate.domain.DepositType;
import com.ownernote.estimate.domain.EstimateAmounts;
import com.ownernote.estimate.domain.EstimateItem;
import com.ownernote.global.domain.Money;
import com.ownernote.global.domain.VatType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class EstimateQueryService {

    /** 저장하지 않고 금액만 계산한다. */
    public EstimatePreviewResponse preview(EstimatePreviewRequest request) {
        List<EstimateItem> items = toItems(request.items());
        Money customDepositAmount = request.depositAmount() == null ? null : new Money(request.depositAmount());

        EstimateAmounts amounts = EstimateAmounts.calculate(items, toDepositType(request), customDepositAmount);

        return EstimatePreviewResponse.of(amounts, items);
    }

    private List<EstimateItem> toItems(List<EstimateItemRequest> requests) {
        List<EstimateItem> items = new ArrayList<>();
        for (EstimateItemRequest request : requests) {
            // 금액 계산에는 자주 쓰는 항목의 ID가 필요하지 않다.
            items.add(EstimateItem.create(
                    null,
                    request.name(),
                    request.quantity(),
                    request.unit(),
                    new Money(request.unitPrice()),
                    toVatType(request),
                    items.size() + 1
            ));
        }
        return items;
    }

    // API와 도메인의 이름이 일부 달라서(NOT_APPLIED, FULL_PREPAYMENT) 직접 짝지어 준다.
    private VatType toVatType(EstimateItemRequest request) {
        return switch (request.vatType()) {
            case EXCLUSIVE -> VatType.EXCLUSIVE;
            case INCLUSIVE -> VatType.INCLUSIVE;
            case NOT_APPLIED -> VatType.NOT_APPLICABLE;
        };
    }

    private DepositType toDepositType(EstimatePreviewRequest request) {
        return switch (request.depositType()) {
            case NONE -> DepositType.NONE;
            case PERCENT_30 -> DepositType.PERCENT_30;
            case PERCENT_50 -> DepositType.PERCENT_50;
            case FULL_PREPAYMENT -> DepositType.FULL;
            case CUSTOM -> DepositType.CUSTOM;
        };
    }
}
