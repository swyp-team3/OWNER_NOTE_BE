package com.ownernote.estimate.service;

import com.ownernote.estimate.controller.dto.EstimateItemRequest;
import com.ownernote.estimate.controller.dto.EstimatePreviewRequest;
import com.ownernote.estimate.controller.dto.EstimatePreviewResponse;
import com.ownernote.estimate.domain.EstimateAmounts;
import com.ownernote.estimate.domain.EstimateItem;
import com.ownernote.global.domain.Money;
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

        EstimateAmounts amounts = EstimateAmounts.calculate(items, request.depositType(), customDepositAmount);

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
                    request.vatType(),
                    items.size() + 1
            ));
        }
        return items;
    }
}
