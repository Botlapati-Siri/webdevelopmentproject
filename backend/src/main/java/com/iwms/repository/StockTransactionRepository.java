package com.iwms.repository;

import com.iwms.entity.StockTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface StockTransactionRepository extends JpaRepository<StockTransaction, Long> {
    List<StockTransaction> findAllByOrderByCreatedAtDesc();
    boolean existsByIdempotencyKey(String idempotencyKey);
}
