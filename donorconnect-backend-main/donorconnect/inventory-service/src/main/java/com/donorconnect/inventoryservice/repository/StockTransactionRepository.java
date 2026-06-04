package com.donorconnect.inventoryservice.repository;

import com.donorconnect.inventoryservice.entity.StockTransaction;
import com.donorconnect.inventoryservice.enums.TransactionType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface StockTransactionRepository extends JpaRepository<StockTransaction, Long> {

    List<StockTransaction> findByComponentId(Long componentId);

    List<StockTransaction> findByTxnType(TransactionType txnType);

    Page<StockTransaction> findAllByOrderByCreatedAtDesc(Pageable pageable);

    List<StockTransaction> findByTxnDateBetween(LocalDate from, LocalDate to);

    /** Count transactions whose createdAt date is today (used by the dashboard's "Today's Transactions" tile) */
    @org.springframework.data.jpa.repository.Query(
        "SELECT COUNT(t) FROM StockTransaction t WHERE FUNCTION('DATE', t.createdAt) = :today")
    long countCreatedOn(@org.springframework.data.repository.query.Param("today") LocalDate today);
}