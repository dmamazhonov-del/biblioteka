package kz.library.dto;

import jakarta.validation.constraints.NotNull;

public record LoanRequest(
        @NotNull(message = "readerId обязателен") Long readerId,
        @NotNull(message = "bookId обязателен") Long bookId) {
}
