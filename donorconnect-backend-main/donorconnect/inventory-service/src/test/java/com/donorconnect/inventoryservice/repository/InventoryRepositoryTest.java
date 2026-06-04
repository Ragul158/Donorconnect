package com.donorconnect.inventoryservice.repository;

import com.donorconnect.inventoryservice.entity.ExpiryWatch;
import com.donorconnect.inventoryservice.entity.InventoryBalance;
import com.donorconnect.inventoryservice.entity.StockTransaction;
import com.donorconnect.inventoryservice.enums.BloodGroup;
import com.donorconnect.inventoryservice.enums.ComponentType;
import com.donorconnect.inventoryservice.enums.ExpiryWatchStatus;
import com.donorconnect.inventoryservice.enums.InventoryStatus;
import com.donorconnect.inventoryservice.enums.RhFactor;
import com.donorconnect.inventoryservice.enums.TransactionType;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Slice tests for the JPA repositories.
 *
 * @DataJpaTest spins up an in-memory H2 database, configures Hibernate
 * for tests, and rolls back after every method. We're testing that our
 * @Query methods and derived method names actually produce the right
 * SQL — these would fail at runtime against MySQL otherwise.
 */
@DataJpaTest
@AutoConfigureTestDatabase
@ActiveProfiles("test")
class InventoryRepositoryTest {

    @Autowired private InventoryBalanceRepository balanceRepo;
    @Autowired private ExpiryWatchRepository      expiryRepo;
    @Autowired private StockTransactionRepository txnRepo;

    @BeforeEach
    void seed() {
        // 3 AVAILABLE: O+ PRBC (qty 1), O+ PRBC (qty 2), A− PLASMA (qty 4)
        balanceRepo.save(balance(101L, BloodGroup.O, RhFactor.POSITIVE, ComponentType.PRBC,    1, InventoryStatus.AVAILABLE));
        balanceRepo.save(balance(102L, BloodGroup.O, RhFactor.POSITIVE, ComponentType.PRBC,    2, InventoryStatus.AVAILABLE));
        balanceRepo.save(balance(103L, BloodGroup.A, RhFactor.NEGATIVE, ComponentType.PLASMA,  4, InventoryStatus.AVAILABLE));
        // 1 ISSUED — should NOT count in any AVAILABLE aggregate
        balanceRepo.save(balance(104L, BloodGroup.B, RhFactor.POSITIVE, ComponentType.PLATELET, 0, InventoryStatus.ISSUED));
        // 1 AVAILABLE but already expired — the data-integrity tier
        InventoryBalance expired = balance(105L, BloodGroup.AB, RhFactor.NEGATIVE, ComponentType.CRYO, 1, InventoryStatus.AVAILABLE);
        expired.setExpiryDate(LocalDate.now().minusDays(2));
        balanceRepo.save(expired);
    }

    @Test
    @DisplayName("sumAvailableQuantity sums only AVAILABLE rows (1+2+4+1 = 8)")
    void sumAvailableQuantity_ignoresNonAvailable() {
        long total = balanceRepo.sumAvailableQuantity();
        assertThat(total).isEqualTo(8L);
    }

    @Test
    @DisplayName("countDistinctAvailableGroups counts unique bloodGroup+rh combos in AVAILABLE rows")
    void countDistinctAvailableGroups_dedupes() {
        // O+ appears twice, A− once, AB− once → 3 distinct (B+ is ISSUED, excluded)
        long groups = balanceRepo.countDistinctAvailableGroups();
        assertThat(groups).isEqualTo(3L);
    }

    @Test
    @DisplayName("countLowStock with threshold=2 returns AVAILABLE rows with quantity<=2")
    void countLowStock_threshold() {
        // qty 1 (O+ PRBC), qty 2 (O+ PRBC), qty 1 (AB− CRYO) → 3
        long low = balanceRepo.countLowStock(2);
        assertThat(low).isEqualTo(3L);
    }

    @Test
    @DisplayName("findAvailableButExpired returns only AVAILABLE rows past expiry")
    void findAvailableButExpired_returnsOnlyExpired() {
        var expired = balanceRepo.findAvailableButExpired(LocalDate.now());
        assertThat(expired).hasSize(1);
        assertThat(expired.get(0).getComponentId()).isEqualTo(105L);
    }

    @Test
    @DisplayName("findLowStock returns rows at or under the threshold")
    void findLowStock_returnsRows() {
        var rows = balanceRepo.findLowStock(2);
        assertThat(rows).extracting(InventoryBalance::getComponentId)
                .containsExactlyInAnyOrder(101L, 102L, 105L);
    }

    @Test
    @DisplayName("ExpiryWatch: existsByComponentIdAndStatus distinguishes OPEN from ACTIONED")
    void expiryWatch_existsByStatus() {
        // One ACTIONED alert for component 201 — the legacy buggy lookup would say "exists"
        ExpiryWatch actioned = ExpiryWatch.builder()
                .componentId(201L)
                .daysToExpire(0)
                .expiryDate(LocalDate.now())
                .flagDate(LocalDate.now().minusDays(7))
                .status(ExpiryWatchStatus.ACTIONED)
                .build();
        expiryRepo.save(actioned);

        // The A1 fix asks: does an OPEN alert exist for component 201?  Answer: no.
        assertThat(expiryRepo.existsByComponentIdAndStatus(201L, ExpiryWatchStatus.OPEN)).isFalse();
        // Sanity: an ACTIONED one does.
        assertThat(expiryRepo.existsByComponentIdAndStatus(201L, ExpiryWatchStatus.ACTIONED)).isTrue();
    }

    @Test
    @DisplayName("ExpiryWatch: countByStatus tallies only the requested status")
    void expiryWatch_countByStatus() {
        expiryRepo.save(expiry(301L, ExpiryWatchStatus.OPEN));
        expiryRepo.save(expiry(302L, ExpiryWatchStatus.OPEN));
        expiryRepo.save(expiry(303L, ExpiryWatchStatus.ACTIONED));

        assertThat(expiryRepo.countByStatus(ExpiryWatchStatus.OPEN)).isEqualTo(2L);
        assertThat(expiryRepo.countByStatus(ExpiryWatchStatus.ACTIONED)).isEqualTo(1L);
    }

    @Test
    @DisplayName("StockTransaction: countCreatedOn returns rows whose createdAt is the given date")
    void txn_countCreatedOn() {
        StockTransaction t1 = txn(101L, TransactionType.RECEIPT);
        StockTransaction t2 = txn(101L, TransactionType.ISSUE);
        txnRepo.save(t1);
        txnRepo.save(t2);

        // createdAt is set by @PrePersist to LocalDateTime.now() — should match today
        long today = txnRepo.countCreatedOn(LocalDate.now());
        assertThat(today).isEqualTo(2L);
        long yesterday = txnRepo.countCreatedOn(LocalDate.now().minusDays(1));
        assertThat(yesterday).isEqualTo(0L);
    }

    // ─── helpers ────────────────────────────────────────────────────

    private InventoryBalance balance(Long compId, BloodGroup bg, RhFactor rh, ComponentType ct,
                                      int qty, InventoryStatus status) {
        return InventoryBalance.builder()
                .componentId(compId)
                .bloodGroup(bg)
                .rhFactor(rh)
                .componentType(ct)
                .expiryDate(LocalDate.now().plusDays(30))
                .bagNumber("BAG-" + compId)
                .quantity(qty)
                .status(status)
                .build();
    }

    private ExpiryWatch expiry(Long compId, ExpiryWatchStatus status) {
        return ExpiryWatch.builder()
                .componentId(compId)
                .daysToExpire(3)
                .expiryDate(LocalDate.now().plusDays(3))
                .flagDate(LocalDate.now())
                .status(status)
                .build();
    }

    private StockTransaction txn(Long compId, TransactionType type) {
        return StockTransaction.builder()
                .componentId(compId)
                .txnType(type)
                .quantity(1)
                .txnDate(LocalDate.now())
                .notes("test")
                .performedBy(1L)
                .build();
    }
}
