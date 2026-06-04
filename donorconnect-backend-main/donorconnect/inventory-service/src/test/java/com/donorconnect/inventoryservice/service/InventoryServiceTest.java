package com.donorconnect.inventoryservice.service;

import com.donorconnect.inventoryservice.dto.request.InventoryEntryRequest;
import com.donorconnect.inventoryservice.dto.request.InventoryStatusUpdateRequest;
import com.donorconnect.inventoryservice.dto.request.StockTransactionRequest;
import com.donorconnect.inventoryservice.dto.response.AttentionItemResponse;
import com.donorconnect.inventoryservice.dto.response.DashboardSummaryResponse;
import com.donorconnect.inventoryservice.dto.response.InventoryBalanceResponse;
import com.donorconnect.inventoryservice.dto.response.StockTransactionResponse;
import com.donorconnect.inventoryservice.entity.ExpiryWatch;
import com.donorconnect.inventoryservice.entity.InventoryBalance;
import com.donorconnect.inventoryservice.entity.StockTransaction;
import com.donorconnect.inventoryservice.enums.BloodGroup;
import com.donorconnect.inventoryservice.enums.ComponentType;
import com.donorconnect.inventoryservice.enums.ExpiryWatchStatus;
import com.donorconnect.inventoryservice.enums.InventoryStatus;
import com.donorconnect.inventoryservice.enums.RhFactor;
import com.donorconnect.inventoryservice.enums.TransactionType;
import com.donorconnect.inventoryservice.exception.ResourceNotFoundException;
import com.donorconnect.inventoryservice.repository.ExpiryWatchRepository;
import com.donorconnect.inventoryservice.repository.InventoryBalanceRepository;
import com.donorconnect.inventoryservice.repository.StockTransactionRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for InventoryService.
 *
 * These tests mock the repository layer with Mockito, so they run in
 * milliseconds and don't need a database. They exercise the business
 * logic — what the service decides to do given a particular input —
 * not the JPA query mappings (those live in the @DataJpaTest class).
 */
@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {

    @Mock
    private InventoryBalanceRepository balanceRepo;

    @Mock
    private StockTransactionRepository txnRepo;

    @Mock
    private ExpiryWatchRepository expiryRepo;

    @InjectMocks
    private InventoryService service;

    @BeforeEach
    void setUp() {
        // These two come from @Value in the real class; set them explicitly here.
        ReflectionTestUtils.setField(service, "lowStockThreshold", 5);
        ReflectionTestUtils.setField(service, "expiryWarningDays", 7);
    }

    // ─── createEntry ────────────────────────────────────────────────

    @Test
    @DisplayName("createEntry: persists balance and writes a RECEIPT transaction")
    void createEntry_persistsBalanceAndWritesReceipt() {
        InventoryEntryRequest req = InventoryEntryRequest.builder()
                .componentId(101L)
                .bloodGroup(BloodGroup.O)
                .rhFactor(RhFactor.POSITIVE)
                .componentType(ComponentType.PRBC)
                .expiryDate(LocalDate.now().plusDays(30))
                .bagNumber("BAG-001")
                .build();

        when(balanceRepo.existsByComponentId(101L)).thenReturn(false);
        when(balanceRepo.save(any(InventoryBalance.class)))
                .thenAnswer(i -> {
                    InventoryBalance b = i.getArgument(0);
                    b.setBalanceId(1L);
                    return b;
                });

        InventoryBalanceResponse resp = service.createEntry(req);

        assertThat(resp).isNotNull();
        assertThat(resp.getComponentId()).isEqualTo(101L);

        // One balance save + one transaction save
        verify(balanceRepo, times(1)).save(any(InventoryBalance.class));

        ArgumentCaptor<StockTransaction> txnCaptor = ArgumentCaptor.forClass(StockTransaction.class);
        verify(txnRepo, times(1)).save(txnCaptor.capture());
        assertThat(txnCaptor.getValue().getTxnType()).isEqualTo(TransactionType.RECEIPT);
        assertThat(txnCaptor.getValue().getComponentId()).isEqualTo(101L);
    }

    @Test
    @DisplayName("createEntry: rejects duplicate componentId with IllegalStateException")
    void createEntry_rejectsDuplicate() {
        InventoryEntryRequest req = InventoryEntryRequest.builder()
                .componentId(101L)
                .bloodGroup(BloodGroup.A)
                .rhFactor(RhFactor.POSITIVE)
                .componentType(ComponentType.PRBC)
                .expiryDate(LocalDate.now().plusDays(30))
                .bagNumber("BAG-002")
                .build();

        when(balanceRepo.existsByComponentId(101L)).thenReturn(true);

        assertThatThrownBy(() -> service.createEntry(req))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already exists");

        verify(balanceRepo, never()).save(any());
        verify(txnRepo, never()).save(any());
    }

    @Test
    @DisplayName("createEntry: creates ExpiryWatch when expiry is within warning window")
    void createEntry_createsExpiryWatchIfNearExpiry() {
        InventoryEntryRequest req = InventoryEntryRequest.builder()
                .componentId(102L)
                .bloodGroup(BloodGroup.B)
                .rhFactor(RhFactor.NEGATIVE)
                .componentType(ComponentType.PLATELET)
                .expiryDate(LocalDate.now().plusDays(3)) // within 7-day window
                .bagNumber("BAG-003")
                .build();

        when(balanceRepo.existsByComponentId(102L)).thenReturn(false);
        when(balanceRepo.save(any(InventoryBalance.class)))
                .thenAnswer(i -> {
                    InventoryBalance b = i.getArgument(0);
                    b.setBalanceId(2L);
                    return b;
                });
        when(expiryRepo.existsByComponentIdAndStatus(102L, ExpiryWatchStatus.OPEN))
                .thenReturn(false);

        service.createEntry(req);

        verify(expiryRepo, times(1)).save(any(ExpiryWatch.class));
    }

    @Test
    @DisplayName("createEntry: does NOT create ExpiryWatch when expiry is well in the future")
    void createEntry_noExpiryWatchIfFarFromExpiry() {
        InventoryEntryRequest req = InventoryEntryRequest.builder()
                .componentId(103L)
                .bloodGroup(BloodGroup.AB)
                .rhFactor(RhFactor.POSITIVE)
                .componentType(ComponentType.PLASMA)
                .expiryDate(LocalDate.now().plusDays(30)) // outside 7-day window
                .bagNumber("BAG-004")
                .build();

        when(balanceRepo.existsByComponentId(103L)).thenReturn(false);
        when(balanceRepo.save(any(InventoryBalance.class)))
                .thenAnswer(i -> {
                    InventoryBalance b = i.getArgument(0);
                    b.setBalanceId(3L);
                    return b;
                });

        service.createEntry(req);

        verify(expiryRepo, never()).save(any(ExpiryWatch.class));
    }

    // ─── updateStatus ───────────────────────────────────────────────

    @Test
    @DisplayName("updateStatus: AVAILABLE → ISSUED decrements quantity and writes ISSUE txn")
    void updateStatus_issued_decrementsQty() {
        InventoryBalance balance = sampleBalance(101L, InventoryStatus.AVAILABLE, 1);
        when(balanceRepo.findByComponentId(101L)).thenReturn(Optional.of(balance));
        when(balanceRepo.save(any())).thenAnswer(i -> i.getArgument(0));

        service.updateStatus(101L, new InventoryStatusUpdateRequest("ISSUED", "to patient"));

        assertThat(balance.getStatus()).isEqualTo(InventoryStatus.ISSUED);
        assertThat(balance.getQuantity()).isEqualTo(0);

        ArgumentCaptor<StockTransaction> txnCaptor = ArgumentCaptor.forClass(StockTransaction.class);
        verify(txnRepo).save(txnCaptor.capture());
        assertThat(txnCaptor.getValue().getTxnType()).isEqualTo(TransactionType.ISSUE);
    }

    @Test
    @DisplayName("updateStatus: status string is case-insensitive (lowercase 'issued' works)")
    void updateStatus_caseInsensitive() {
        InventoryBalance balance = sampleBalance(101L, InventoryStatus.AVAILABLE, 1);
        when(balanceRepo.findByComponentId(101L)).thenReturn(Optional.of(balance));
        when(balanceRepo.save(any())).thenAnswer(i -> i.getArgument(0));

        service.updateStatus(101L, new InventoryStatusUpdateRequest("issued", "lowercase test"));

        assertThat(balance.getStatus()).isEqualTo(InventoryStatus.ISSUED);
    }

    @Test
    @DisplayName("updateStatus: throws ResourceNotFoundException when component is missing")
    void updateStatus_missingComponent_throws() {
        when(balanceRepo.findByComponentId(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateStatus(999L,
                new InventoryStatusUpdateRequest("ISSUED", "x")))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(balanceRepo, never()).save(any());
    }

    @Test
    @DisplayName("updateStatus: QUARANTINED → AVAILABLE (release) restores quantity")
    void updateStatus_releaseRestoresQty() {
        InventoryBalance balance = sampleBalance(101L, InventoryStatus.QUARANTINED, 0);
        when(balanceRepo.findByComponentId(101L)).thenReturn(Optional.of(balance));
        when(balanceRepo.save(any())).thenAnswer(i -> i.getArgument(0));

        service.updateStatus(101L, new InventoryStatusUpdateRequest("AVAILABLE", "false-positive cleared"));

        assertThat(balance.getStatus()).isEqualTo(InventoryStatus.AVAILABLE);
        assertThat(balance.getQuantity()).isEqualTo(1); // restored from 0

        ArgumentCaptor<StockTransaction> txnCaptor = ArgumentCaptor.forClass(StockTransaction.class);
        verify(txnRepo).save(txnCaptor.capture());
        assertThat(txnCaptor.getValue().getTxnType()).isEqualTo(TransactionType.RELEASE);
    }

    // ─── createTransaction ──────────────────────────────────────────

    @Test
    @DisplayName("createTransaction: rejects when resulting quantity would be negative")
    void createTransaction_rejectsNegativeQty() {
        InventoryBalance balance = sampleBalance(101L, InventoryStatus.AVAILABLE, 1);
        when(balanceRepo.findByComponentId(101L)).thenReturn(Optional.of(balance));

        StockTransactionRequest req = new StockTransactionRequest();
        req.setComponentId(101L);
        req.setTxnType(TransactionType.ISSUE);
        req.setQuantity(5); // would push qty to -4
        req.setNotes("over-issue attempt");

        assertThatThrownBy(() -> service.createTransaction(req))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Insufficient stock");

        verify(balanceRepo, never()).save(any());
        verify(txnRepo, never()).save(any());
    }

    @Test
    @DisplayName("createTransaction: RECEIPT increases balance and persists txn")
    void createTransaction_receiptIncreasesQty() {
        InventoryBalance balance = sampleBalance(101L, InventoryStatus.AVAILABLE, 1);
        when(balanceRepo.findByComponentId(101L)).thenReturn(Optional.of(balance));
        when(balanceRepo.save(any())).thenAnswer(i -> i.getArgument(0));

        StockTransactionRequest req = new StockTransactionRequest();
        req.setComponentId(101L);
        req.setTxnType(TransactionType.RECEIPT);
        req.setQuantity(2);

        service.createTransaction(req);

        assertThat(balance.getQuantity()).isEqualTo(3);
        verify(txnRepo, times(1)).save(any(StockTransaction.class));
    }

    // ─── getDashboardSummary ────────────────────────────────────────

    @Test
    @DisplayName("getDashboardSummary: aggregates 6 numbers from repositories")
    void dashboardSummary_assemblesAllSixNumbers() {
        when(balanceRepo.sumAvailableQuantity()).thenReturn(42L);
        when(balanceRepo.countDistinctAvailableGroups()).thenReturn(6L);
        when(balanceRepo.countLowStock(5)).thenReturn(3L);
        when(expiryRepo.countByStatus(ExpiryWatchStatus.OPEN)).thenReturn(2L);
        when(txnRepo.countCreatedOn(any(LocalDate.class))).thenReturn(11L);

        DashboardSummaryResponse summary = service.getDashboardSummary();

        assertThat(summary.getTotalAvailableUnits()).isEqualTo(42L);
        assertThat(summary.getBloodGroupsInStock()).isEqualTo(6L);
        assertThat(summary.getTotalBloodGroups()).isEqualTo(8);
        assertThat(summary.getLowStockCount()).isEqualTo(3L);
        assertThat(summary.getExpiryAlertCount()).isEqualTo(2L);
        assertThat(summary.getTodaysTransactionCount()).isEqualTo(11L);
    }

    // ─── getAttentionFeed ───────────────────────────────────────────

    @Test
    @DisplayName("getAttentionFeed: tiers items so integrity comes before expiry comes before lowstock")
    void attentionFeed_orderedByTier() {
        LocalDate today = LocalDate.now();

        // Tier 3: low stock
        InventoryBalance low = sampleBalance(201L, InventoryStatus.AVAILABLE, 2);
        when(balanceRepo.findLowStock(5)).thenReturn(List.of(low));

        // Tier 1: AVAILABLE but expired
        InventoryBalance integrity = sampleBalance(202L, InventoryStatus.AVAILABLE, 1);
        integrity.setExpiryDate(today.minusDays(2));
        when(balanceRepo.findAvailableButExpired(today)).thenReturn(List.of(integrity));

        // Tier 2a: overdue expiry alert
        ExpiryWatch overdue = sampleExpiryWatch(1L, 203L, today.minusDays(1));
        when(expiryRepo.findOpenAndOverdue(today)).thenReturn(List.of(overdue));

        // Tier 2b: warning window
        ExpiryWatch soon = sampleExpiryWatch(2L, 204L, today.plusDays(2));
        when(expiryRepo.findOpenWithinWindow(any(), any())).thenReturn(List.of(soon));

        List<AttentionItemResponse> feed = service.getAttentionFeed();

        assertThat(feed).hasSize(4);
        // Integrity (tier 1) must come before expiry (tier 2) and lowstock (tier 3)
        assertThat(feed.get(0).getKind()).isEqualTo("integrity");
        assertThat(feed.get(feed.size() - 1).getKind()).isEqualTo("lowstock");
    }

    @Test
    @DisplayName("getAttentionFeed: returns empty list when there is nothing to flag")
    void attentionFeed_emptyWhenAllClear() {
        when(balanceRepo.findLowStock(5)).thenReturn(List.of());
        when(balanceRepo.findAvailableButExpired(any())).thenReturn(List.of());
        when(expiryRepo.findOpenAndOverdue(any())).thenReturn(List.of());
        when(expiryRepo.findOpenWithinWindow(any(), any())).thenReturn(List.of());

        List<AttentionItemResponse> feed = service.getAttentionFeed();

        assertThat(feed).isEmpty();
    }

    // ─── createExpiryWatchIfAbsent (the A1 fix) ─────────────────────

    @Test
    @DisplayName("createExpiryWatchIfAbsent: skips creation when an OPEN alert already exists")
    void expiryWatch_skipsIfOpenAlertExists() {
        when(expiryRepo.existsByComponentIdAndStatus(301L, ExpiryWatchStatus.OPEN))
                .thenReturn(true);

        service.createExpiryWatchIfAbsent(301L, LocalDate.now().plusDays(2), 2);

        verify(expiryRepo, never()).save(any(ExpiryWatch.class));
    }

    @Test
    @DisplayName("createExpiryWatchIfAbsent: creates a new alert when prior alert was ACTIONED")
    void expiryWatch_createsWhenPriorWasActioned() {
        // Simulates the A1 bug: an old ACTIONED alert exists, but we want a new OPEN one.
        when(expiryRepo.existsByComponentIdAndStatus(302L, ExpiryWatchStatus.OPEN))
                .thenReturn(false);

        service.createExpiryWatchIfAbsent(302L, LocalDate.now().plusDays(1), 1);

        verify(expiryRepo, times(1)).save(any(ExpiryWatch.class));
    }

    // ─── Helpers ────────────────────────────────────────────────────

    private InventoryBalance sampleBalance(Long componentId, InventoryStatus status, int qty) {
        InventoryBalance b = InventoryBalance.builder()
                .balanceId(componentId)
                .componentId(componentId)
                .bloodGroup(BloodGroup.O)
                .rhFactor(RhFactor.POSITIVE)
                .componentType(ComponentType.PRBC)
                .expiryDate(LocalDate.now().plusDays(30))
                .bagNumber("BAG-" + componentId)
                .quantity(qty)
                .status(status)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        return b;
    }

    private ExpiryWatch sampleExpiryWatch(Long expiryId, Long componentId, LocalDate expiryDate) {
        return ExpiryWatch.builder()
                .expiryId(expiryId)
                .componentId(componentId)
                .daysToExpire((int) (expiryDate.toEpochDay() - LocalDate.now().toEpochDay()))
                .expiryDate(expiryDate)
                .flagDate(LocalDate.now())
                .status(ExpiryWatchStatus.OPEN)
                .build();
    }
}
