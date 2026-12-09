package kz.library.dto;

import kz.library.entity.Book;

public record BookResponse(Long id, String title, String isbn, Integer publishYear,
                           Integer totalCopies, Integer availableCopies,
                           Long authorId, String authorName) {

    public static BookResponse from(Book book) {
        return new BookResponse(
                book.getId(),
                book.getTitle(),
                book.getIsbn(),
                book.getPublishYear(),
                book.getTotalCopies(),
                book.getAvailableCopies(),
                book.getAuthor().getId(),
                book.getAuthor().getFullName());
    }
}
