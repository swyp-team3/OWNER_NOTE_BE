package com.ownernote.invoice.service;

import com.ownernote.common.exception.BusinessException;
import com.ownernote.common.exception.CommonErrorCode;
import com.ownernote.deal.domain.Deal;
import com.ownernote.deal.repository.DealRepository;
import com.ownernote.estimate.domain.Estimate;
import com.ownernote.estimate.domain.EstimateStatus;
import com.ownernote.estimate.repository.EstimateRepository;
import com.ownernote.global.domain.Money;
import com.ownernote.invoice.controller.dto.InvoiceContextPayment;
import com.ownernote.invoice.controller.dto.InvoiceContextResponse;
import com.ownernote.invoice.repository.InvoiceRepository;
import com.ownernote.payment.domain.Payment;
import com.ownernote.payment.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InvoiceQueryService {

    private final DealRepository dealRepository;
    private final EstimateRepository estimateRepository;
    private final PaymentRepository paymentRepository;
    private final InvoiceRepository invoiceRepository;

    public InvoiceContextResponse getInvoiceContext(Long memberId, Long dealId) {
        Deal deal = dealRepository.findByDealIdAndMemberId(dealId, memberId)
                .orElseThrow(() -> new BusinessException(CommonErrorCode.RESOURCE_NOT_FOUND));
        deal.validateInvoiceable(invoiceRepository.existsByDealId(dealId));

        Estimate estimate = estimateRepository.findByDealIdAndStatusNot(dealId, EstimateStatus.CANCELED)
                .orElseThrow(() -> new BusinessException(CommonErrorCode.RESOURCE_NOT_FOUND, "거래에 유효한 견적서가 없습니다."));
        List<Payment> payments = paymentRepository.findByDealIdOrderByPaidDateAscPaymentIdAsc(dealId);
        List<Money> depositCoveredAmounts = estimate.depositCoveredAmounts(payments.stream().map(Payment::getAmount).toList());

        Money receivedAmount = Money.sum(payments.stream().map(Payment::getAmount).toList());
        Money remainingAmount = estimate.remainingAmount(Money.ZERO, receivedAmount).max(Money.ZERO);

        List<InvoiceContextPayment> paymentItems = IntStream.range(0, payments.size())
                .mapToObj(index -> InvoiceContextPayment.of(payments.get(index), depositCoveredAmounts.get(index)))
                .toList();

        return InvoiceContextResponse.of(deal, estimate, paymentItems, receivedAmount, remainingAmount);
    }
}
