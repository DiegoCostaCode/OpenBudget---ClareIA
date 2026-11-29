package br.com.diegocosta.openbudget.finance.controller;

import br.com.diegocosta.openbudget.common.exception.GlobalExceptionHandler;
import br.com.diegocosta.openbudget.finance.dto.transaction.projection.MonthlyProjectionResponseDTO;
import br.com.diegocosta.openbudget.finance.dto.transaction.projection.ProjectionSummaryDTO;
import br.com.diegocosta.openbudget.finance.model.enums.FinancialHealthStatus;
import br.com.diegocosta.openbudget.finance.service.TransactionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class TransactionControllerTest {

    @Mock
    private TransactionService transactionService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        TransactionController controller = new TransactionController(transactionService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("GET /transaction/generateview/ returns 400 when range exceeds 366 days")
    void shouldReturn400WhenRangeExceeds366Days() throws Exception {
        LocalDate start = LocalDate.of(2026, 1, 1);
        LocalDate end = LocalDate.of(2027, 1, 5);
        when(transactionService.generateProjection(30, start, end))
                .thenThrow(new IllegalArgumentException("Date range must not exceed 366 days"));

        mockMvc.perform(get("/transaction/generateview/")
                        .param("startDate", "2026-01-01")
                        .param("endDate", "2027-01-05"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("GET /transaction/generateview/ returns 400 when ISO date format is invalid")
    void shouldReturn400WhenDateFormatIsInvalid() throws Exception {
        mockMvc.perform(get("/transaction/generateview/")
                        .param("startDate", "2026-99-99")
                        .param("endDate", "2026-11-30"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("GET /transaction/generateview/ serializes isCustomPeriod and period metrics accurately")
    void shouldReturn200WithCustomPeriodSummaryJson() throws Exception {
        LocalDate start = LocalDate.of(2026, 11, 1);
        LocalDate end = LocalDate.of(2026, 11, 30);

        ProjectionSummaryDTO summary = new ProjectionSummaryDTO(
                new BigDecimal("10000.00"),
                new BigDecimal("30.00"),
                new BigDecimal("3000.00"),
                new BigDecimal("7000.00"),
                new BigDecimal("70.00"),
                new BigDecimal("4000.00"),
                17,
                new BigDecimal("235.29"),
                new BigDecimal("0.00"),
                new BigDecimal("235.29"),
                FinancialHealthStatus.HEALTHY,
                start,
                end,
                true,
                new BigDecimal("15000.00"),
                new BigDecimal("10000.00"),
                new BigDecimal("3000.00"),
                new BigDecimal("12000.00"),
                LocalDate.of(2026, 11, 15),
                List.of(),
                List.of()
        );

        when(transactionService.generateProjection(30, start, end))
                .thenReturn(new MonthlyProjectionResponseDTO(summary, List.of()));

        mockMvc.perform(get("/transaction/generateview/")
                        .param("startDate", "2026-11-01")
                        .param("endDate", "2026-11-30"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.isCustomPeriod").value(true))
                .andExpect(jsonPath("$.summary.periodStartDate").value("2026-11-01"))
                .andExpect(jsonPath("$.summary.periodEndDate").value("2026-11-30"))
                .andExpect(jsonPath("$.summary.todayBalance").value(15000.00))
                .andExpect(jsonPath("$.summary.minBalance").value(12000.00))
                .andExpect(jsonPath("$.summary.minBalanceDate").value("2026-11-15"));
    }
}
