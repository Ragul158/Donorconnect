package com.donorconnect.inventoryservice.controller;

import com.donorconnect.inventoryservice.dto.response.DashboardSummaryResponse;
import com.donorconnect.inventoryservice.security.JwtAuthenticationFilter;
import com.donorconnect.inventoryservice.service.InventoryService;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Slice test for InventoryController.
 *
 * @WebMvcTest brings up just the web layer (no DB, no full Spring context).
 * We mock the service so we're testing the HTTP routing, request mapping,
 * security rules, and JSON serialization in isolation.
 */
@WebMvcTest(controllers = InventoryController.class)
@ActiveProfiles("test")
class InventoryControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @MockBean private InventoryService inventoryService;
    // Mock the JWT filter so it doesn't try to validate real tokens
    @MockBean private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Test
    @WithMockUser(roles = "INVENTORY_CONTROLLER")
    void dashboardSummary_returns200WithExpectedShape() throws Exception {
        DashboardSummaryResponse summary = DashboardSummaryResponse.builder()
                .totalAvailableUnits(42L)
                .bloodGroupsInStock(6L)
                .totalBloodGroups(8)
                .lowStockCount(3L)
                .expiryAlertCount(2L)
                .todaysTransactionCount(11L)
                .build();
        when(inventoryService.getDashboardSummary()).thenReturn(summary);

        mockMvc.perform(get("/api/v1/inventory/dashboard/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalAvailableUnits").value(42))
                .andExpect(jsonPath("$.data.bloodGroupsInStock").value(6))
                .andExpect(jsonPath("$.data.lowStockCount").value(3))
                .andExpect(jsonPath("$.data.expiryAlertCount").value(2))
                .andExpect(jsonPath("$.data.todaysTransactionCount").value(11));
    }

    @Test
    @WithMockUser(roles = "INVENTORY_CONTROLLER")
    void attentionFeed_returns200WithEmptyList() throws Exception {
        when(inventoryService.getAttentionFeed()).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/inventory/dashboard/attention"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    @WithMockUser(roles = "DONOR") // wrong role
    void dashboardSummary_returns403ForUnauthorisedRole() throws Exception {
        mockMvc.perform(get("/api/v1/inventory/dashboard/summary"))
                .andExpect(status().isForbidden());
    }
}
