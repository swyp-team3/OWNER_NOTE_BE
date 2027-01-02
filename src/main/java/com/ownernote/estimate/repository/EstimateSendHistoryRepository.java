package com.ownernote.estimate.repository;

import com.ownernote.estimate.domain.EstimateSendHistory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EstimateSendHistoryRepository extends JpaRepository<EstimateSendHistory, Long> {
}
