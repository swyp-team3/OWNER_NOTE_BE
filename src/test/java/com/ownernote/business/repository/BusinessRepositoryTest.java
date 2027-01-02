package com.ownernote.business.repository;

import com.ownernote.business.domain.Business;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class BusinessRepositoryTest {

    @Autowired
    private BusinessRepository businessRepository;

    @Test
    @DisplayName("회원의 사업장을 잠그며 조회하고 사업장이 없으면 빈 값을 반환한다")
    void findsBusinessOfMemberForUpdate() {
        Business business = businessRepository.save(Business.create(1L));
        businessRepository.save(Business.create(2L));

        assertThat(businessRepository.findByMemberIdForUpdate(1L)).contains(business);
        assertThat(businessRepository.findByMemberIdForUpdate(3L)).isEmpty();
    }
}
