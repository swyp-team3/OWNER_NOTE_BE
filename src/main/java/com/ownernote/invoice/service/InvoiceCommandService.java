package com.ownernote.invoice.service;

import com.ownernote.common.exception.BusinessException;
import com.ownernote.common.exception.CommonErrorCode;
import com.ownernote.deal.domain.Deal;
import com.ownernote.deal.repository.DealRepository;
import com.ownernote.invoice.controller.dto.SkipInvoiceResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Transactional
public class InvoiceCommandService {

    private final DealRepository dealRepository;
    private final Clock clock;

    public SkipInvoiceResponse skipInvoice(Long memberId, Long dealId) {
        Deal deal = dealRepository.findByDealIdAndMemberId(dealId, memberId)
                .orElseThrow(() -> new BusinessException(CommonErrorCode.RESOURCE_NOT_FOUND));

        deal.skipInvoice(LocalDateTime.now(clock));

        return SkipInvoiceResponse.from(deal);
    }
}
