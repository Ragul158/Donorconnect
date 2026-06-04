package com.donorconnect.inventoryservice.repository;

import com.donorconnect.inventoryservice.entity.InventoryBalance;
import com.donorconnect.inventoryservice.enums.*;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.*;

@Repository
public interface InventoryBalanceRepository extends JpaRepository<InventoryBalance, Long> {

    Optional<InventoryBalance> findByComponentId(Long componentId);

    List<InventoryBalance> findByBloodGroup(BloodGroup bloodGroup);

    List<InventoryBalance> findByBloodGroupAndRhFactor(BloodGroup bloodGroup, RhFactor rhFactor);

    List<InventoryBalance> findByBloodGroupAndComponentTypeAndStatus(
            BloodGroup bloodGroup, ComponentType componentType, InventoryStatus status);

    List<InventoryBalance> findByStatus(InventoryStatus status);

    List<InventoryBalance> findByBloodGroupAndRhFactorAndComponentTypeAndStatus(
            BloodGroup bloodGroup, RhFactor rhFactor, ComponentType type, InventoryStatus status);

    /** Low stock: AVAILABLE components where quantity <= threshold */
    @Query("SELECT i FROM InventoryBalance i WHERE i.status = 'AVAILABLE' AND i.quantity <= :threshold")
    List<InventoryBalance> findLowStock(@Param("threshold") int threshold);

    /** Summary grid query: group by bloodGroup + componentType */
    @Query("SELECT i.bloodGroup, i.componentType, SUM(i.quantity) FROM InventoryBalance i " +
           "WHERE i.status = 'AVAILABLE' GROUP BY i.bloodGroup, i.componentType")
    List<Object[]> getSummaryGrid();

    /** Total available units across the whole bank (one number, computed in SQL) */
    @Query("SELECT COALESCE(SUM(i.quantity), 0) FROM InventoryBalance i WHERE i.status = 'AVAILABLE'")
    long sumAvailableQuantity();

    /** Distinct blood-group + Rh combinations currently in stock (AVAILABLE) */
    @Query("SELECT COUNT(DISTINCT CONCAT(i.bloodGroup, i.rhFactor)) FROM InventoryBalance i WHERE i.status = 'AVAILABLE'")
    long countDistinctAvailableGroups();

    /** Count AVAILABLE rows below or equal to the low-stock threshold */
    @Query("SELECT COUNT(i) FROM InventoryBalance i WHERE i.status = 'AVAILABLE' AND i.quantity <= :threshold")
    long countLowStock(@Param("threshold") int threshold);

    /** AVAILABLE rows whose expiry has already passed — the data-integrity tier */
    @Query("SELECT i FROM InventoryBalance i WHERE i.status = 'AVAILABLE' AND i.expiryDate < :today")
    List<InventoryBalance> findAvailableButExpired(@Param("today") LocalDate today);

    boolean existsByComponentId(Long componentId);
}