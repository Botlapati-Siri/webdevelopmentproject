package com.iwms.repository;

import com.iwms.entity.NotificationRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface NotificationRepository extends JpaRepository<NotificationRecord, Long> {
    List<NotificationRecord> findAllByOrderByCreatedAtDesc();
    Optional<NotificationRecord> findByProductIdAndWarehouseIdAndResolvedFalse(Long productId, Long warehouseId);
}
