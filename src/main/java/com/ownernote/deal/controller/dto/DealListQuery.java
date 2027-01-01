package com.ownernote.deal.controller.dto;

/**
 * view를 생략하면 전체 목록을 조회합니다. stage는 전체 목록에서만 사용하는 필터입니다.
 */
public record DealListQuery(
        DealListView view,
        DealStage stage,
        Integer page,
        Integer size
) {
}
