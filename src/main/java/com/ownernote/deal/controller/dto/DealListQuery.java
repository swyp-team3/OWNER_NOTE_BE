package com.ownernote.deal.controller.dto;

import com.ownernote.deal.domain.DealStatus;

/**
 * view를 생략하면 전체 목록을 조회합니다. status는 전체 목록에서만 사용하는 필터입니다.
 */
public record DealListQuery(
        DealListView view,
        DealStatus status,
        Integer page,
        Integer size
) {
}
