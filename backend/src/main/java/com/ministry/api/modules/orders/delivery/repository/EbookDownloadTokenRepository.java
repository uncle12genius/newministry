package com.ministry.api.modules.orders.delivery.repository;

import com.ministry.api.modules.orders.delivery.entity.EbookDownloadToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface EbookDownloadTokenRepository extends JpaRepository<EbookDownloadToken, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM EbookDownloadToken t WHERE t.tokenHash = :hash")
    Optional<EbookDownloadToken> findByTokenHashForUpdate(@Param("hash") String hash);
}
