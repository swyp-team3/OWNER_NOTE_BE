package com.ownernote.estimate.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
public class EstimateSendHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long estimateSendHistoryId;

    @Column(nullable = false)
    private Long estimateId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SendChannel channel;

    @Column(nullable = false, length = 500)
    private String message;

    @Column(nullable = false)
    private LocalDateTime sendRequestedAt;

    public static EstimateSendHistory create(Long estimateId, SendChannel channel, String message, LocalDateTime sendRequestedAt) {
        EstimateSendHistory estimateSendHistory = new EstimateSendHistory();
        estimateSendHistory.estimateId = estimateId;
        estimateSendHistory.channel = channel;
        estimateSendHistory.message = message;
        estimateSendHistory.sendRequestedAt = sendRequestedAt;
        return estimateSendHistory;
    }
}
