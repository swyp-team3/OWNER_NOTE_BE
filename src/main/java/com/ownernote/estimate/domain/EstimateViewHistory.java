package com.ownernote.estimate.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EstimateViewHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long estimateViewHistoryId;

    @Column(nullable = false)
    private Long estimateId;

    @Column(nullable = false)
    private LocalDateTime viewedAt;

    public static EstimateViewHistory create(Long estimateId, LocalDateTime viewedAt) {
        EstimateViewHistory estimateViewHistory = new EstimateViewHistory();
        estimateViewHistory.estimateId = estimateId;
        estimateViewHistory.viewedAt = viewedAt;
        return estimateViewHistory;
    }
}
