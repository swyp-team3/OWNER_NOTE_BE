package com.ownernote.deal.controller;

import com.ownernote.auth.controller.LoginMember;
import com.ownernote.deal.controller.dto.DealListResponse;
import com.ownernote.deal.controller.dto.EstimateConfirmedDealListResponse;
import com.ownernote.deal.controller.dto.DealSummaryResponse;
import com.ownernote.deal.controller.dto.WorkCompletedUnpaidDealListResponse;
import com.ownernote.deal.controller.dto.WorkInProgressDealListResponse;
import com.ownernote.deal.domain.DealStatus;
import com.ownernote.deal.service.DealQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;

@RestController
@RequestMapping("/api/v1/deals")
@RequiredArgsConstructor
public class DealController {

    private final DealQueryService dealQueryService;

    @GetMapping
    public ResponseEntity<DealListResponse> getDeals(
            @LoginMember Long memberId,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month,
            @RequestParam(required = false) DealStatus status
    ) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(dealQueryService.getDeals(memberId, month, status));
    }

    @GetMapping("/estimate-confirmed")
    public ResponseEntity<EstimateConfirmedDealListResponse> getEstimateConfirmedDeals(@LoginMember Long memberId) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(dealQueryService.getEstimateConfirmedDeals(memberId));
    }

    @GetMapping("/work-in-progress")
    public ResponseEntity<WorkInProgressDealListResponse> getWorkInProgressDeals(@LoginMember Long memberId) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(dealQueryService.getWorkInProgressDeals(memberId));
    }

    @GetMapping("/work-completed-unpaid")
    public ResponseEntity<WorkCompletedUnpaidDealListResponse> getWorkCompletedUnpaidDeals(@LoginMember Long memberId) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(dealQueryService.getWorkCompletedUnpaidDeals(memberId));
    }

    @GetMapping("/summary")
    public ResponseEntity<DealSummaryResponse> getSummary(@LoginMember Long memberId) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(dealQueryService.getSummary(memberId));
    }
}
