package kz.library.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record BookRequest(
        @NotBlank(message = "Название обязательно") String title,
        @NotBlank(message = "ISBN обязателен") String isbn,
        @NotNull(message = "Год издания обязателен")
        @Positive(message = "Год издания должен быть положительным") Integer publishYear,
        @NotNull(message = "Количество экземпляров обязательно")
        @Positive(message = "Количество экземпляров должно быть больше 0") Integer totalCopies,
        @NotNull(message = "authorId обязателен") Long authorId) {
}
