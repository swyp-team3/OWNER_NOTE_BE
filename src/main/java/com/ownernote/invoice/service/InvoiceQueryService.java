package com.ownernote.invoice.service;

import com.ownernote.business.domain.Business;
import com.ownernote.business.repository.BusinessRepository;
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
import com.ownernote.invoice.controller.dto.InvoicePreviewBusiness;
import com.ownernote.invoice.controller.dto.InvoicePreviewItem;
import com.ownernote.invoice.controller.dto.InvoicePreviewRequest;
import com.ownernote.invoice.controller.dto.InvoicePreviewResponse;
import com.ownernote.invoice.domain.AdjustmentType;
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
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InvoiceQueryService {

    private final DealRepository dealRepository;
    private final EstimateRepository estimateRepository;
    private final PaymentRepository paymentRepository;
    private final InvoiceRepository invoiceRepository;
    private final BusinessRepository businessRepository;
    private final Clock clock;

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

    /**
     * 청구서를 보내기 전에 화면에 보여 줄 값을 계산한다. 아무것도 저장하거나 바꾸지 않는다.
     */
    public InvoicePreviewResponse previewInvoice(Long memberId, Long dealId, InvoicePreviewRequest request) {
        Deal deal = dealRepository.findByDealIdAndMemberId(dealId, memberId)
                .orElseThrow(() -> new BusinessException(CommonErrorCode.RESOURCE_NOT_FOUND));
        deal.validateInvoiceable(invoiceRepository.existsByDealId(dealId));

        Estimate estimate = estimateRepository.findByDealIdAndStatusNot(dealId, EstimateStatus.CANCELED)
                .orElseThrow(() -> new BusinessException(CommonErrorCode.RESOURCE_NOT_FOUND, "거래에 유효한 견적서가 없습니다."));
        List<Payment> payments = paymentRepository.findByDealIdOrderByPaidDateAscPaymentIdAsc(dealId);
        List<Money> paymentAmounts = payments.stream().map(Payment::getAmount).toList();

        List<InvoiceAdjustment> adjustments = request.adjustments().stream()
                .map(adjustment -> InvoiceAdjustment.create(
                        AdjustmentType.valueOf(adjustment.adjustmentType().name()),
                        adjustment.title(),
                        adjustment.reason(),
                        adjustment.quantity(),
                        new Money(adjustment.unitPrice()),
                        adjustment.vatType()))
                .toList();
        InvoiceDraft draft = InvoiceDraft.calculate(estimate, adjustments, Money.sum(paymentAmounts));

        LocalDate today = LocalDate.now(clock);
        Deal.validatePaymentDueDate(request.paymentDueDate(), today);
        LocalDate paymentDueDate = request.paymentDueDate() != null ? request.paymentDueDate() : deal.getPaymentDueDate();

        Business business = businessRepository.findById(deal.getBusinessId())
                .orElseThrow(() -> new BusinessException(CommonErrorCode.RESOURCE_NOT_FOUND));
        OptionalInt depositCompletedIndex = estimate.depositCompletedIndex(paymentAmounts);
        LocalDate depositCoveredDate = depositCompletedIndex.isPresent()
                ? payments.get(depositCompletedIndex.getAsInt()).getPaidDate()
                : null;

        List<InvoicePreviewItem> items = new ArrayList<>(estimate.getItems().stream()
                .map(InvoicePreviewItem::from)
                .toList());
        IntStream.range(0, adjustments.size())
                .mapToObj(index -> InvoicePreviewItem.of(adjustments.get(index), request.adjustments().get(index).unit()))
                .forEach(items::add);

        return new InvoicePreviewResponse(
                estimate.getCustomerName(),
                estimate.getCustomerCompanyName(),
                today,
                paymentDueDate,
                InvoicePreviewBusiness.from(business),
                items,
                draft.supplyAmount().amount(),
                draft.vatAmount().amount(),
                draft.totalAmount().amount(),
                draft.deductionAmount().amount(),
                estimate.getDepositAmount().amount(),
                depositCoveredDate,
                draft.paidAmountAtIssue().amount(),
                draft.billingAmount().amount(),
                request.customerNote());
    }
}
