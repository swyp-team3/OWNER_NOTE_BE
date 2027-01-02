package com.ownernote.invoice.controller;

import com.ownernote.auth.controller.LoginMember;
import com.ownernote.invoice.controller.dto.InvoiceContextResponse;
import com.ownernote.invoice.controller.dto.InvoicePreviewRequest;
import com.ownernote.invoice.controller.dto.InvoicePreviewResponse;
import com.ownernote.invoice.controller.dto.SendInvoiceRequest;
import com.ownernote.invoice.controller.dto.SendInvoiceResponse;
import com.ownernote.invoice.controller.dto.SkipInvoiceResponse;
import com.ownernote.invoice.service.InvoiceCommandService;
import com.ownernote.invoice.service.InvoiceQueryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/deals")
@RequiredArgsConstructor
public class InvoiceController {

    private final InvoiceQueryService invoiceQueryService;
    private final InvoiceCommandService invoiceCommandService;

    @GetMapping("/{dealId}/invoice-context")
    public InvoiceContextResponse getInvoiceContext(@LoginMember Long memberId, @PathVariable Long dealId) {
        return invoiceQueryService.getInvoiceContext(memberId, dealId);
    }

    @PostMapping("/{dealId}/invoice/preview")
    public InvoicePreviewResponse previewInvoice(
            @LoginMember Long memberId,
            @PathVariable Long dealId,
            @Valid @RequestBody InvoicePreviewRequest request
    ) {
        return invoiceQueryService.previewInvoice(memberId, dealId, request);
    }

    @PostMapping("/{dealId}/invoice")
    public SendInvoiceResponse sendInvoice(
            @LoginMember Long memberId,
            @PathVariable Long dealId,
            @Valid @RequestBody SendInvoiceRequest request
    ) {
        return invoiceCommandService.sendInvoice(memberId, dealId, request);
    }

    @PostMapping("/{dealId}/invoice/skip")
    public SkipInvoiceResponse skipInvoice(@LoginMember Long memberId, @PathVariable Long dealId) {
        return invoiceCommandService.skipInvoice(memberId, dealId);
    }
}
