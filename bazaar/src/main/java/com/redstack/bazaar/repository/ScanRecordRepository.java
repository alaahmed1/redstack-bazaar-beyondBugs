
package com.redstack.bazaar.repository;

import com.redstack.bazaar.entity.ScanRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ScanRecordRepository
        extends JpaRepository<ScanRecord, UUID> {

    /** Scan history, newest first. */
    List<ScanRecord> findAllByOrderByTimestampDesc();

    boolean existsByProduct_IdAndInputAndUsername(
            UUID productId, String input, String username);
}
