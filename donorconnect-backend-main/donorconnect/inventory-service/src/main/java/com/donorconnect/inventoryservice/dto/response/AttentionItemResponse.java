package com.donorconnect.inventoryservice.dto.response;

import lombok.*;

/**
 * A single row in the dashboard's "needs attention" feed.
 * The server builds and sorts these so the client just renders them.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AttentionItemResponse {

    /** "integrity" | "expiry" | "lowstock" — drives the icon on the frontend */
    private String kind;

    /** "error" | "warning" — drives the colour on the frontend */
    private String severity;

    /** Stable unique key for React rendering */
    private String id;

    /** Component ID this item refers to (nullable for low-stock-by-group items) */
    private Long componentId;

    /** Headline text already formatted for display */
    private String title;

    /** Sub-text below the title */
    private String detail;

    /** Server-assigned sort weight; lower = more urgent. Client uses it directly. */
    private int sortKey;
}
