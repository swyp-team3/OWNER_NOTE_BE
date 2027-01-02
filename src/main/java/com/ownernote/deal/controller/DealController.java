package com.ownernote.deal.controller;

import com.ownernote.auth.controller.LoginMember;
import com.ownernote.deal.controller.dto.ChangeWorkScheduleRequest;
import com.ownernote.deal.controller.dto.CompleteWorkResponse;
import com.ownernote.deal.controller.dto.ConfirmWorkResponse;
import com.ownernote.deal.controller.dto.DealListResponse;
import com.ownernote.deal.controller.dto.EstimateConfirmedDealListResponse;
import com.ownernote.deal.controller.dto.DealSummaryResponse;
import com.ownernote.deal.controller.dto.WorkCompletedUnpaidDealListResponse;
import com.ownernote.deal.controller.dto.WorkScheduleResponse;
import com.ownernote.deal.controller.dto.WorkInProgressDealListResponse;
import com.ownernote.deal.domain.DealStatus;
import com.ownernote.deal.service.DealCommandService;
import com.ownernote.deal.service.DealQueryService;
import com.ownernote.estimate.controller.dto.CreateDealRequest;
import com.ownernote.estimate.controller.dto.EstimateSendResponse;
import com.ownernote.estimate.service.EstimateCommandService;
import com.ownernote.global.http.IdempotencyKey;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;

@RestController
@RequestMapping("/api/v1/deals")
@RequiredArgsConstructor
public class DealController {

    private final DealQueryService dealQueryService;
    private final DealCommandService dealCommandService;
    private final EstimateCommandService estimateCommandService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EstimateSendResponse createDeal(
            @LoginMember Long memberId,
            @RequestHeader(name = IdempotencyKey.HEADER, required = false) String idempotencyKey,
            @Valid @RequestBody CreateDealRequest request
    ) {
        return estimateCommandService.createDeal(memberId, new IdempotencyKey(idempotencyKey), request);
    }

    @GetMapping
    public DealListResponse getDeals(
            @LoginMember Long memberId,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month,
            @RequestParam(required = false) DealStatus status
    ) {
        return dealQueryService.getDeals(memberId, month, status);
    }

    @GetMapping("/estimate-confirmed")
    public EstimateConfirmedDealListResponse getEstimateConfirmedDeals(@LoginMember Long memberId) {
        return dealQueryService.getEstimateConfirmedDeals(memberId);
    }

    @GetMapping("/work-in-progress")
    public WorkInProgressDealListResponse getWorkInProgressDeals(@LoginMember Long memberId) {
        return dealQueryService.getWorkInProgressDeals(memberId);
    }

    @GetMapping("/work-completed-unpaid")
    public WorkCompletedUnpaidDealListResponse getWorkCompletedUnpaidDeals(@LoginMember Long memberId) {
        return dealQueryService.getWorkCompletedUnpaidDeals(memberId);
    }

    @PostMapping("/{dealId}/work/confirm")
    public ConfirmWorkResponse confirmWork(@LoginMember Long memberId, @PathVariable Long dealId) {
        return dealCommandService.confirmWork(memberId, dealId);
    }

    @PostMapping("/{dealId}/work/complete")
    public CompleteWorkResponse completeWork(@LoginMember Long memberId, @PathVariable Long dealId) {
        return dealCommandService.completeWork(memberId, dealId);
    }

    @PatchMapping("/{dealId}/work-schedule")
    public WorkScheduleResponse changeWorkSchedule(
            @LoginMember Long memberId,
            @PathVariable Long dealId,
            @Valid @RequestBody ChangeWorkScheduleRequest request
    ) {
        return dealCommandService.changeWorkSchedule(memberId, dealId, request.workScheduledDate());
    }

    @GetMapping("/summary")
    public DealSummaryResponse getSummary(@LoginMember Long memberId) {
        return dealQueryService.getSummary(memberId);
    }
}
