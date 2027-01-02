package com.ownernote.deal.service;

import com.ownernote.common.controller.dto.FieldError;
import com.ownernote.common.controller.dto.FieldErrorCode;
import com.ownernote.common.exception.BusinessException;
import com.ownernote.common.exception.CommonErrorCode;
import com.ownernote.deal.controller.dto.DealListItem;
import com.ownernote.deal.controller.dto.DealListResponse;
import com.ownernote.deal.controller.dto.DealSummaryResponse;
import com.ownernote.deal.controller.dto.EstimateConfirmedDealListItem;
import com.ownernote.deal.controller.dto.EstimateConfirmedDealListResponse;
import com.ownernote.deal.controller.dto.WorkCompletedUnpaidDealListItem;
import com.ownernote.deal.controller.dto.WorkCompletedUnpaidDealListResponse;
import com.ownernote.deal.controller.dto.WorkInProgressDealListItem;
import com.ownernote.deal.controller.dto.WorkInProgressDealListResponse;
import com.ownernote.deal.domain.DealStatus;
import com.ownernote.deal.repository.DealRepository;
import com.ownernote.deal.repository.WorkCompletedUnpaidDealRow;
import com.ownernote.estimate.domain.Estimate;
import com.ownernote.estimate.domain.EstimateStatus;
import com.ownernote.global.domain.Money;
import com.ownernote.invoice.repository.InvoiceAdjustmentRow;
import com.ownernote.invoice.repository.InvoiceRepository;
import com.ownernote.payment.repository.PaymentAmountRow;
import com.ownernote.payment.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.EnumMap;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DealQueryService {

    private final DealRepository dealRepository;
    private final PaymentRepository paymentRepository;
    private final InvoiceRepository invoiceRepository;
    private final Clock clock;

    public DealListResponse getDeals(Long memberId, YearMonth month, DealStatus status) {
        YearMonth thisMonth = YearMonth.now(clock);
        YearMonth targetMonth = month == null ? thisMonth : month;
        if (targetMonth.isAfter(thisMonth)) {
            throw new BusinessException(
                    CommonErrorCode.VALIDATION_FAILED,
                    List.of(new FieldError("month", FieldErrorCode.INVALID_VALUE)));
        }

        List<DealListItem> items = dealRepository
                .findMonthlyDeals(memberId, status, targetMonth.atDay(1).atStartOfDay(), targetMonth.plusMonths(1).atDay(1).atStartOfDay(), EstimateStatus.CANCELED)
                .stream()
                .map(row -> DealListItem.from(row, clock.getZone()))
                .toList();

        return DealListResponse.of(items);
    }

    public EstimateConfirmedDealListResponse getEstimateConfirmedDeals(Long memberId) {
        List<EstimateConfirmedDealListItem> items = dealRepository
                .findDealsByStatusOrderedBySchedule(memberId, DealStatus.ESTIMATE_CONFIRMED, EstimateStatus.CANCELED)
                .stream()
                .map(row -> EstimateConfirmedDealListItem.of(row, clock.getZone()))
                .toList();

        return EstimateConfirmedDealListResponse.of(items);
    }

    public WorkInProgressDealListResponse getWorkInProgressDeals(Long memberId) {
        List<WorkInProgressDealListItem> items = dealRepository
                .findDealsByStatusOrderedBySchedule(memberId, DealStatus.WORK_IN_PROGRESS, EstimateStatus.CANCELED)
                .stream()
                .map(row -> WorkInProgressDealListItem.of(row, clock.getZone()))
                .toList();

        return WorkInProgressDealListResponse.of(items);
    }

    public WorkCompletedUnpaidDealListResponse getWorkCompletedUnpaidDeals(Long memberId) {
        List<WorkCompletedUnpaidDealRow> rows = dealRepository.findWorkCompletedUnpaidDeals(
                memberId, DealStatus.PAYMENT_PENDING, DealStatus.WORK_COMPLETED, EstimateStatus.CANCELED);
        List<Long> dealIds = rows.stream().map(WorkCompletedUnpaidDealRow::getDealId).toList();
        Map<Long, Money> receivedAmounts = sumReceivedAmounts(dealIds);
        Map<Long, Money> adjustmentAmounts = sumAdjustmentAmounts(dealIds);
        LocalDate today = LocalDate.now(clock);

        List<WorkCompletedUnpaidDealListItem> items = rows.stream()
                .map(row -> WorkCompletedUnpaidDealListItem.of(
                        row,
                        Estimate.remainingAmount(
                                row.getTotalAmount(),
                                adjustmentAmounts.getOrDefault(row.getDealId(), Money.ZERO),
                                receivedAmounts.getOrDefault(row.getDealId(), Money.ZERO)),
                        today))
                .toList();

        return WorkCompletedUnpaidDealListResponse.of(items);
    }

    private Map<Long, Money> sumReceivedAmounts(List<Long> dealIds) {
        return paymentRepository.findAmountsByDealIds(dealIds).stream()
                .collect(Collectors.toMap(PaymentAmountRow::getDealId, PaymentAmountRow::getAmount, Money::plus));
    }

    private Map<Long, Money> sumAdjustmentAmounts(List<Long> dealIds) {
        return invoiceRepository.findAdjustmentsByDealIds(dealIds).stream()
                .collect(Collectors.toMap(
                        InvoiceAdjustmentRow::getDealId,
                        row -> new Money(row.getAdjustmentType().getSign() * row.getAmount().amount()),
                        Money::plus));
    }

    public DealSummaryResponse getSummary(Long memberId) {
        LocalDate today = LocalDate.now(clock);

        Map<DealStatus, Long> countsByStatus = new EnumMap<>(DealStatus.class);
        dealRepository.countByStatus(memberId)
                .forEach(count -> countsByStatus.put(count.getStatus(), count.getDealCount()));

        long scheduledTodayCount = dealRepository.countScheduledBetween(
                memberId, DealStatus.WORK_IN_PROGRESS, today.atStartOfDay(), today.plusDays(1).atStartOfDay());
        long overdueCount = dealRepository.countPaymentDueBefore(memberId, DealStatus.PAYMENT_PENDING, today);

        return DealSummaryResponse.of(countsByStatus, scheduledTodayCount, overdueCount);
    }
}
