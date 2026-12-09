package kz.library.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ReaderRequest(
        @NotBlank(message = "ФИО читателя обязательно") String fullName,
        @NotBlank(message = "Email обязателен")
        @Email(message = "Некорректный email") String email,
        @NotBlank(message = "Телефон обязателен")
        @Pattern(regexp = "^\\+?[0-9\\-() ]{7,20}$", message = "Некорректный номер телефона") String phone) {
}
