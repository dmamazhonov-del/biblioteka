package kz.library.dto;

import java.time.LocalDateTime;

/** Единый формат ошибки: timestamp, status, error, message, path. */
public record ErrorResponse(LocalDateTime timestamp, int status, String error, String message, String path) {
}
