package kz.library.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AuthorRequest(
        @NotBlank(message = "ФИО автора обязательно") String fullName,
        @NotNull(message = "Год рождения обязателен")
        @Positive(message = "Год рождения должен быть положительным") Integer birthYear) {
}
