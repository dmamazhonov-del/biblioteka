package kz.library.exception;

/** Некорректные данные запроса (бизнес-уровень) → 400. */
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) {
        super(message);
    }
}
