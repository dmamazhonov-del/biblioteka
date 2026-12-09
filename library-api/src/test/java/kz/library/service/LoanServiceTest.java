package kz.library.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import kz.library.dto.LoanRequest;
import kz.library.dto.LoanResponse;
import kz.library.entity.Author;
import kz.library.entity.Book;
import kz.library.entity.Loan;
import kz.library.entity.Reader;
import kz.library.exception.ConflictException;
import kz.library.exception.NotFoundException;
import kz.library.repository.BookRepository;
import kz.library.repository.LoanRepository;
import kz.library.repository.ReaderRepository;

@ExtendWith(MockitoExtension.class)
class LoanServiceTest {

    private static final Long BOOK_ID = 1L;
    private static final Long READER_ID = 2L;
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 1);

    @Mock
    private LoanRepository loanRepository;
    @Mock
    private BookRepository bookRepository;
    @Mock
    private ReaderRepository readerRepository;

    private LoanService loanService;

    @BeforeEach
    void setUp() {
        // «Сегодня» зафиксировано: 2026-12-01
        Clock clock = Clock.fixed(Instant.parse("2026-12-01T10:00:00Z"), ZoneOffset.UTC);
        loanService = new LoanService(loanRepository, bookRepository, readerRepository, clock);
    }

    @Test
    @DisplayName("Выдача: dueDate = сегодня + 14 дней, availableCopies уменьшается на 1 (правило 4)")
    void issue_success() {
        Book book = book(2);
        when(bookRepository.findByIdForUpdate(BOOK_ID)).thenReturn(Optional.of(book));
        when(readerRepository.findById(READER_ID)).thenReturn(Optional.of(reader()));
        when(loanRepository.save(any(Loan.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LoanResponse response = loanService.issue(new LoanRequest(READER_ID, BOOK_ID));

        assertThat(book.getAvailableCopies()).isEqualTo(1);
        assertThat(response.loanDate()).isEqualTo(TODAY);
        assertThat(response.dueDate()).isEqualTo(TODAY.plusDays(14));
        assertThat(response.returnDate()).isNull();
    }

    @Test
    @DisplayName("Правило 1: нет свободных экземпляров → ConflictException (409)")
    void issue_noAvailableCopies_throwsConflict() {
        when(bookRepository.findByIdForUpdate(BOOK_ID)).thenReturn(Optional.of(book(0)));
        when(readerRepository.findById(READER_ID)).thenReturn(Optional.of(reader()));

        assertThrows(ConflictException.class, () -> loanService.issue(new LoanRequest(READER_ID, BOOK_ID)));

        verify(loanRepository, never()).save(any());
    }

    @Test
    @DisplayName("Правило 2: у читателя уже 3 невозвращённые книги → ConflictException (409)")
    void issue_readerHasThreeActiveLoans_throwsConflict() {
        when(bookRepository.findByIdForUpdate(BOOK_ID)).thenReturn(Optional.of(book(5)));
        when(readerRepository.findById(READER_ID)).thenReturn(Optional.of(reader()));
        when(loanRepository.countByReaderIdAndReturnDateIsNull(READER_ID)).thenReturn(3L);

        assertThrows(ConflictException.class, () -> loanService.issue(new LoanRequest(READER_ID, BOOK_ID)));

        verify(loanRepository, never()).save(any());
    }

    @Test
    @DisplayName("Правило 3: у читателя есть просроченная выдача → ConflictException (409)")
    void issue_readerHasOverdueLoan_throwsConflict() {
        when(bookRepository.findByIdForUpdate(BOOK_ID)).thenReturn(Optional.of(book(5)));
        when(readerRepository.findById(READER_ID)).thenReturn(Optional.of(reader()));
        when(loanRepository.existsByReaderIdAndReturnDateIsNullAndDueDateBefore(eq(READER_ID), eq(TODAY)))
                .thenReturn(true);

        assertThrows(ConflictException.class, () -> loanService.issue(new LoanRequest(READER_ID, BOOK_ID)));

        verify(loanRepository, never()).save(any());
    }

    @Test
    @DisplayName("Книга не найдена → NotFoundException (404)")
    void issue_bookNotFound_throwsNotFound() {
        when(bookRepository.findByIdForUpdate(BOOK_ID)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> loanService.issue(new LoanRequest(READER_ID, BOOK_ID)));
    }

    @Test
    @DisplayName("Правило 4: при возврате availableCopies увеличивается на 1, returnDate = сегодня")
    void returnBook_success() {
        Book book = book(0);
        Loan loan = loan(book, null);
        when(loanRepository.findById(10L)).thenReturn(Optional.of(loan));
        when(bookRepository.findByIdForUpdate(BOOK_ID)).thenReturn(Optional.of(book));

        LoanResponse response = loanService.returnBook(10L);

        assertThat(book.getAvailableCopies()).isEqualTo(1);
        assertThat(response.returnDate()).isEqualTo(TODAY);
    }

    @Test
    @DisplayName("Правило 5: повторный возврат → ConflictException (409)")
    void returnBook_alreadyReturned_throwsConflict() {
        Book book = book(1);
        Loan loan = loan(book, TODAY.minusDays(1));
        when(loanRepository.findById(10L)).thenReturn(Optional.of(loan));

        assertThrows(ConflictException.class, () -> loanService.returnBook(10L));

        assertThat(book.getAvailableCopies()).isEqualTo(1);   // счётчик не изменился
    }

    // ----- вспомогательные методы -----

    private Book book(int availableCopies) {
        Author author = new Author();
        author.setId(7L);
        author.setFullName("Test Author");
        author.setBirthYear(1900);

        Book book = new Book();
        book.setId(BOOK_ID);
        book.setTitle("Test Book");
        book.setIsbn("978-0-00-000000-0");
        book.setPublishYear(2000);
        book.setTotalCopies(5);
        book.setAvailableCopies(availableCopies);
        book.setAuthor(author);
        return book;
    }

    private Reader reader() {
        Reader reader = new Reader();
        reader.setId(READER_ID);
        reader.setFullName("Test Reader");
        reader.setEmail("reader@example.com");
        reader.setPhone("+77001234567");
        return reader;
    }

    private Loan loan(Book book, LocalDate returnDate) {
        Loan loan = new Loan();
        loan.setId(10L);
        loan.setBook(book);
        loan.setReader(reader());
        loan.setLoanDate(TODAY.minusDays(3));
        loan.setDueDate(TODAY.plusDays(11));
        loan.setReturnDate(returnDate);
        return loan;
    }
}
