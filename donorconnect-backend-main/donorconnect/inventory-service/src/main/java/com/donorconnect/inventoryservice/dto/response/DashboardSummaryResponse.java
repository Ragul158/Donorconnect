package com.donorconnect.inventoryservice.dto.response;

import lombok.*;

/**
 * Aggregated KPI tiles for the inventory dashboard.
 * Every number here is computed by the database — no client-side filtering.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DashboardSummaryResponse {

    /** SUM(quantity) for all AVAILABLE rows */
    private long totalAvailableUnits;

    /** Distinct bloodGroup+rhFactor combos in stock (max 8: A/B/AB/O × +/−) */
    private long bloodGroupsInStock;

    /** Total possible blood group combinations (constant; here for convenience) */
    private int totalBloodGroups;

    /** Count of AVAILABLE rows at or below the low-stock threshold */
    private long lowStockCount;

    /** Count of OPEN expiry-watch rows */
    private long expiryAlertCount;

    /** Number of stock transactions created today (server clock) */
    private long todaysTransactionCount;
}
