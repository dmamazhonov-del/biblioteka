package kz.library.exception;

/** Сущность не найдена → 404. */
public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) {
        super(message);
    }
}
