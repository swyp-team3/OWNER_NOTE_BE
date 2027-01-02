package com.ownernote.deal.repository;

import java.time.LocalDateTime;

public interface ScheduledDealRow {

    Long getDealId();

    String getName();

    String getCustomerName();

    LocalDateTime getScheduledAt();
}
