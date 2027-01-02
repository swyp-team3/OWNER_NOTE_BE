package com.ownernote.invoice.service;

import com.ownernote.common.exception.BusinessException;
import com.ownernote.common.exception.CommonErrorCode;
import com.ownernote.deal.domain.Deal;
import com.ownernote.deal.repository.DealRepository;
import com.ownernote.estimate.domain.Estimate;
import com.ownernote.estimate.domain.EstimateStatus;
import com.ownernote.estimate.repository.EstimateRepository;
import com.ownernote.global.domain.Money;
import com.ownernote.invoice.controller.dto.InvoiceResponse;
import com.ownernote.invoice.controller.dto.SendInvoiceRequest;
import com.ownernote.invoice.controller.dto.SendInvoiceResponse;
import com.ownernote.invoice.controller.dto.SkipInvoiceResponse;
import com.ownernote.invoice.domain.AdjustmentType;
import com.ownernote.invoice.domain.Invoice;
import com.ownernote.invoice.domain.InvoiceAdjustment;
import com.ownernote.invoice.domain.InvoiceDraft;
import com.ownernote.invoice.repository.InvoiceRepository;
import com.ownernote.payment.domain.Payment;
import com.ownernote.payment.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class InvoiceCommandService {

    private final DealRepository dealRepository;
    private final EstimateRepository estimateRepository;
    private final PaymentRepository paymentRepository;
    private final InvoiceRepository invoiceRepository;
    private final Clock clock;

    public SendInvoiceResponse sendInvoice(Long memberId, Long dealId, SendInvoiceRequest request) {
        Deal deal = findDeal(memberId, dealId);
        deal.validateInvoiceable(invoiceRepository.existsByDealId(dealId));

        Estimate estimate = findEstimate(dealId);
        List<Payment> payments = paymentRepository.findByDealIdOrderByPaidDateAscPaymentIdAsc(dealId);
        Money paidAmount = Money.sum(payments.stream().map(Payment::getAmount).toList());
        List<InvoiceAdjustment> adjustments = request.adjustments().stream()
                .map(adjustment -> InvoiceAdjustment.create(
                        AdjustmentType.valueOf(adjustment.adjustmentType().name()),
                        adjustment.title(),
                        adjustment.reason(),
                        adjustment.quantity(),
                        adjustment.unit(),
                        new Money(adjustment.unitPrice()),
                        adjustment.vatType()))
                .toList();
        InvoiceDraft draft = InvoiceDraft.calculate(estimate, adjustments, paidAmount);

        LocalDateTime now = LocalDateTime.now(clock);
        if (request.paymentDueDate() != null) {
            deal.changePaymentDueDate(request.paymentDueDate(), LocalDate.now(clock));
        }
        deal.sendInvoice(now, draft.billingAmount());
        Invoice invoice = invoiceRepository.save(Invoice.issue(
                dealId, Invoice.numberOf(now.toLocalDate(), dealId), draft, request.customerNote(), now));

        InvoiceResponse invoiceResponse = InvoiceResponse.of(invoice, deal, estimate, payments, clock.getZone());
        return SendInvoiceResponse.of(deal, invoiceResponse);
    }

    public SkipInvoiceResponse skipInvoice(Long memberId, Long dealId) {
        Deal deal = findDeal(memberId, dealId);

        deal.skipInvoice(LocalDateTime.now(clock));

        return SkipInvoiceResponse.from(deal);
    }

    private Deal findDeal(Long memberId, Long dealId) {
        return dealRepository.findByDealIdAndMemberId(dealId, memberId)
                .orElseThrow(() -> new BusinessException(CommonErrorCode.RESOURCE_NOT_FOUND));
    }

    private Estimate findEstimate(Long dealId) {
        return estimateRepository.findByDealIdAndStatusNot(dealId, EstimateStatus.CANCELED)
                .orElseThrow(() -> new BusinessException(CommonErrorCode.RESOURCE_NOT_FOUND, "거래에 유효한 견적서가 없습니다."));
    }
}
