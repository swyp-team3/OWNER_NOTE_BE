package com.ownernote.business.repository;

import com.ownernote.business.domain.Business;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface BusinessRepository extends JpaRepository<Business, Long> {

    /** 트랜잭션이 끝날 때까지 같은 사업장의 다른 잠금 조회를 기다리게 한다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Business b where b.memberId = :memberId")
    Optional<Business> findByMemberIdForUpdate(@Param("memberId") Long memberId);
}
