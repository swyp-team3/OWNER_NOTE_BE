package com.ownernote.estimate.controller;

import com.ownernote.estimate.controller.dto.EstimatePreviewRequest;
import com.ownernote.estimate.controller.dto.EstimatePreviewResponse;
import com.ownernote.estimate.service.EstimateQueryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/estimates")
public class EstimateController {

    private final EstimateQueryService estimateQueryService;

    @PostMapping("/preview")
    public EstimatePreviewResponse preview(@Valid @RequestBody EstimatePreviewRequest request) {
        return estimateQueryService.preview(request);
    }
}
