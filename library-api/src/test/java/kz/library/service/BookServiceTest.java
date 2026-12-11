package kz.library.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import kz.library.dto.BookRequest;
import kz.library.entity.Author;
import kz.library.entity.Book;
import kz.library.exception.BadRequestException;
import kz.library.exception.ConflictException;
import kz.library.repository.AuthorRepository;
import kz.library.repository.BookRepository;
import kz.library.repository.LoanRepository;

@ExtendWith(MockitoExtension.class)
class BookServiceTest {

    @Mock
    private BookRepository bookRepository;
    @Mock
    private AuthorRepository authorRepository;
    @Mock
    private LoanRepository loanRepository;

    private BookService bookService;

    @BeforeEach
    void setUp() {
        bookService = new BookService(bookRepository, authorRepository, loanRepository);
    }

    @Test
    @DisplayName("Правило 7: повторяющийся ISBN → ConflictException (409)")
    void create_duplicateIsbn_throwsConflict() {
        when(bookRepository.existsByIsbn("978-1")).thenReturn(true);

        assertThrows(ConflictException.class, () -> bookService.create(request("978-1", 3)));

        verify(bookRepository, never()).save(any());
    }

    @Test
    @DisplayName("Правило 6: totalCopies меньше количества выданных → BadRequestException (400)")
    void update_totalCopiesLessThanOnLoan_throwsBadRequest() {
        Book book = new Book();
        book.setId(1L);
        when(bookRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(book));
        when(authorRepository.findById(5L)).thenReturn(Optional.of(new Author()));
        when(loanRepository.countByBookIdAndReturnDateIsNull(1L)).thenReturn(3L);

        assertThrows(BadRequestException.class, () -> bookService.update(1L, request("978-1", 2)));
    }

    @Test
    @DisplayName("Правило 8: у книги есть невозвращённые выдачи → ConflictException (409)")
    void delete_withActiveLoans_throwsConflict() {
        Book book = new Book();
        book.setId(1L);
        when(bookRepository.findById(1L)).thenReturn(Optional.of(book));
        when(loanRepository.existsByBookIdAndReturnDateIsNull(1L)).thenReturn(true);

        assertThrows(ConflictException.class, () -> bookService.delete(1L));

        verify(bookRepository, never()).delete(any(Book.class));
    }

    private BookRequest request(String isbn, int totalCopies) {
        return new BookRequest("Title", isbn, 2020, totalCopies, 5L);
    }
}
