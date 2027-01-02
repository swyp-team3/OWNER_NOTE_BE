package com.ownernote.deal.service;

import com.ownernote.auth.service.AuthError;
import com.ownernote.auth.service.AuthException;
import com.ownernote.deal.domain.Deal;
import com.ownernote.deal.repository.DealRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class DealAccessService {

    private final DealRepository deals;

    public Deal requireOwnedDeal(Long memberId, Long dealId) {
        return deals.findByDealIdAndMemberId(dealId, memberId)
                .orElseThrow(() -> new AuthException(AuthError.RESOURCE_NOT_FOUND));
    }
}
