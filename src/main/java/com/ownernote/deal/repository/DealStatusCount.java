package com.ownernote.deal.repository;

import com.ownernote.deal.domain.DealStatus;

public interface DealStatusCount {

    DealStatus getStatus();

    Long getDealCount();
}
