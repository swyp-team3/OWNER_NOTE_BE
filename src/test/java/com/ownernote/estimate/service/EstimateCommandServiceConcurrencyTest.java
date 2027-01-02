package com.ownernote.estimate.service;

import com.ownernote.business.repository.BusinessRepository;
import com.ownernote.deal.repository.DealRepository;
import com.ownernote.estimate.controller.dto.CreateDealRequest;
import com.ownernote.estimate.controller.dto.EstimateItemRequest;
import com.ownernote.estimate.controller.dto.EstimateSendResponse;
import com.ownernote.estimate.domain.DepositType;
import com.ownernote.estimate.domain.Estimate;
import com.ownernote.estimate.domain.SendChannel;
import com.ownernote.estimate.repository.EstimateRepository;
import com.ownernote.estimate.repository.EstimateSendHistoryRepository;
import com.ownernote.global.domain.VatType;
import com.ownernote.global.http.IdempotencyKey;
import com.ownernote.support.BusinessFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.IntFunction;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 여러 스레드의 트랜잭션이 서로 보여야 하므로 테스트 트랜잭션을 쓰지 않고 직접 정리한다.
 */
@SpringBootTest
class EstimateCommandServiceConcurrencyTest {

    private static final Long MEMBER_ID = 9_001L;
    private static final int REQUEST_COUNT = 5;

    @Autowired
    private EstimateCommandService estimateCommandService;

    @Autowired
    private BusinessRepository businessRepository;

    @Autowired
    private DealRepository dealRepository;

    @Autowired
    private EstimateRepository estimateRepository;

    @Autowired
    private EstimateSendHistoryRepository estimateSendHistoryRepository;

    @BeforeEach
    void saveBusiness() {
        businessRepository.save(BusinessFixture.business(MEMBER_ID));
    }

    @AfterEach
    void cleanUp() {
        estimateSendHistoryRepository.deleteAll();
        estimateRepository.deleteAll();
        dealRepository.deleteAll();
        businessRepository.deleteAll();
    }

    @Test
    @DisplayName("같은 키로 동시에 요청해도 거래는 하나만 만들고 모두 같은 결과를 받는다")
    void createsOneDealForSameKey() throws Exception {
        List<EstimateSendResponse> responses = sendConcurrently(index -> "same-key");

        assertThat(responses).hasSize(REQUEST_COUNT).containsOnly(responses.getFirst());
        assertThat(dealRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("다른 견적을 동시에 보내도 견적번호가 겹치지 않는다")
    void numbersWithoutDuplicates() throws Exception {
        sendConcurrently(index -> "key-" + index);

        assertThat(estimateRepository.findAll()).extracting(Estimate::getEstimateNumber)
                .hasSize(REQUEST_COUNT)
                .doesNotHaveDuplicates();
    }

    private List<EstimateSendResponse> sendConcurrently(IntFunction<String> keyOf) throws Exception {
        CreateDealRequest request = new CreateDealRequest(
                "청소", null, null, null,
                List.of(new EstimateItemRequest("청소", BigDecimal.ONE, null, 80_000L, VatType.EXCLUSIVE, null)),
                DepositType.NONE, null, null, null, SendChannel.SMS, "견적서 보내드려요", null);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<EstimateSendResponse>> futures = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(REQUEST_COUNT)) {
            for (int index = 0; index < REQUEST_COUNT; index++) {
                IdempotencyKey key = new IdempotencyKey(keyOf.apply(index));
                futures.add(executor.submit(() -> {
                    start.await();
                    return estimateCommandService.createDeal(MEMBER_ID, key, request);
                }));
            }
            start.countDown();

            List<EstimateSendResponse> responses = new ArrayList<>();
            for (Future<EstimateSendResponse> future : futures) {
                responses.add(future.get());
            }
            return responses;
        }
    }
}
