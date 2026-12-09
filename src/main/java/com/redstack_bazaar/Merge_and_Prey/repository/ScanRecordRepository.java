package com.redstack_bazaar.Merge_and_Prey.repository;

import com.redstack_bazaar.Merge_and_Prey.Entities.ScanRecord;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ScanRecordRepository extends JpaRepository<ScanRecord, UUID> {
    @Override
    @EntityGraph(attributePaths = {"product", "scannedBy"})
    List<ScanRecord> findAll(Sort sort);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT scan FROM ScanRecord scan WHERE scan.id = :scanId")
    Optional<ScanRecord> findByIdForUpdate(@Param("scanId") UUID scanId);
}
