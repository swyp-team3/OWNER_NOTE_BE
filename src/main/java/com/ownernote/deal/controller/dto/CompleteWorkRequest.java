package com.ownernote.deal.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CompleteWorkRequest(WorkCompletionInvoiceChoice invoiceChoice) {
}
