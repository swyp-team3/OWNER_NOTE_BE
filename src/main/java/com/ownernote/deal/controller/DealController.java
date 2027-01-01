package com.ownernote.deal.controller;

import com.ownernote.auth.mock.LoginMember;
import com.ownernote.deal.controller.dto.DealSummaryResponse;
import com.ownernote.deal.service.DealQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/deals")
@RequiredArgsConstructor
public class DealController {

    private final DealQueryService dealQueryService;

    @GetMapping("/summary")
    public ResponseEntity<DealSummaryResponse> getSummary(@LoginMember Long memberId) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(dealQueryService.getSummary(memberId));
    }
}
