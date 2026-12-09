package kz.library.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import kz.library.dto.LoanResponse;
import kz.library.exception.ConflictException;
import kz.library.service.LoanService;

@WebMvcTest(LoanController.class)
class LoanControllerTest {

    private final MockMvc mockMvc;

    @MockitoBean
    private LoanService loanService;

    LoanControllerTest(@Autowired MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Test
    @DisplayName("POST /api/loans → 201 и данные выдачи")
    void issue_validRequest_returns201() throws Exception {
        LocalDate today = LocalDate.of(2026, 12, 1);
        LoanResponse response = new LoanResponse(1L, 2L, "Clean Code", 3L, "Reader", today, today.plusDays(14), null);
        when(loanService.issue(any())).thenReturn(response);

        mockMvc.perform(post("/api/loans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"readerId\":3,\"bookId\":2}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dueDate").value("2026-12-15"));
    }

    @Test
    @DisplayName("POST /api/loans без bookId → 400")
    void issue_missingBookId_returns400() throws Exception {
        mockMvc.perform(post("/api/loans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"readerId\":3}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("POST /api/loans/5/return — уже возвращённая выдача → 409")
    void returnBook_alreadyReturned_returns409() throws Exception {
        when(loanService.returnBook(5L)).thenThrow(new ConflictException("Выдача уже возвращена"));

        mockMvc.perform(post("/api/loans/5/return"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }
}
