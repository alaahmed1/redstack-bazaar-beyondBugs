
package com.redstack.bazaar.repository;

import com.redstack.bazaar.entity.ScanRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ScanRecordRepository
        extends JpaRepository<ScanRecord, UUID> {

    boolean existsByProduct_IdAndInputAndUsername(
            UUID productId, String input, String username);
}
