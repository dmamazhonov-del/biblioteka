package kz.library.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import kz.library.dto.LoanRequest;
import kz.library.dto.LoanResponse;
import kz.library.entity.Book;
import kz.library.entity.Loan;
import kz.library.entity.Reader;
import kz.library.exception.ConflictException;
import kz.library.exception.NotFoundException;
import kz.library.repository.BookRepository;
import kz.library.repository.LoanRepository;
import kz.library.repository.LoanSpecifications;
import kz.library.repository.ReaderRepository;

@Service
public class LoanService {

    static final int LOAN_DAYS = 14;
    static final int MAX_ACTIVE_LOANS = 3;

    private final LoanRepository loanRepository;
    private final BookRepository bookRepository;
    private final ReaderRepository readerRepository;
    private final Clock clock;

    public LoanService(LoanRepository loanRepository, BookRepository bookRepository,
                       ReaderRepository readerRepository, Clock clock) {
        this.loanRepository = loanRepository;
        this.bookRepository = bookRepository;
        this.readerRepository = readerRepository;
        this.clock = clock;
    }

    /** Выдать книгу читателю. */
    @Transactional
    public LoanResponse issue(LoanRequest request) {
        // findByIdForUpdate блокирует строку книги до конца транзакции
        Book book = bookRepository.findByIdForUpdate(request.bookId())
                .orElseThrow(() -> new NotFoundException("Книга с id=" + request.bookId() + " не найдена"));
        Reader reader = readerRepository.findById(request.readerId())
                .orElseThrow(() -> new NotFoundException("Читатель с id=" + request.readerId() + " не найден"));
        LocalDate today = LocalDate.now(clock);

        // правило 1: нет свободных экземпляров
        if (book.getAvailableCopies() <= 0) {
            throw new ConflictException("Нет свободных экземпляров книги с id=" + book.getId());
        }
        // правило 3: есть просроченная выдача
        if (loanRepository.existsByReaderIdAndReturnDateIsNullAndDueDateBefore(reader.getId(), today)) {
            throw new ConflictException("У читателя есть просроченная книга — новую выдать нельзя");
        }
        // правило 2: не более 3 невозвращённых книг
        if (loanRepository.countByReaderIdAndReturnDateIsNull(reader.getId()) >= MAX_ACTIVE_LOANS) {
            throw new ConflictException("У читателя уже " + MAX_ACTIVE_LOANS + " невозвращённые книги");
        }

        Loan loan = new Loan();
        loan.setBook(book);
        loan.setReader(reader);
        loan.setLoanDate(today);
        loan.setDueDate(today.plusDays(LOAN_DAYS));

        book.setAvailableCopies(book.getAvailableCopies() - 1);                  // правило 4
        return LoanResponse.from(loanRepository.save(loan));
    }

    /** Вернуть книгу. */
    @Transactional
    public LoanResponse returnBook(Long loanId) {
        Loan loan = loanRepository.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Выдача с id=" + loanId + " не найдена"));

        // правило 5: повторный возврат запрещён
        if (loan.getReturnDate() != null) {
            throw new ConflictException("Выдача с id=" + loanId + " уже возвращена");
        }

        Book book = bookRepository.findByIdForUpdate(loan.getBook().getId())
                .orElseThrow(() -> new NotFoundException("Книга выдачи с id=" + loanId + " не найдена"));

        loan.setReturnDate(LocalDate.now(clock));
        book.setAvailableCopies(book.getAvailableCopies() + 1);                  // правило 4
        return LoanResponse.from(loan);
    }

    /** Список выдач с необязательными фильтрами readerId и active. */
    @Transactional(readOnly = true)
    public List<LoanResponse> findAll(Long readerId, Boolean active) {
        if (readerId != null && !readerRepository.existsById(readerId)) {
            throw new NotFoundException("Читатель с id=" + readerId + " не найден");
        }
        Specification<Loan> spec = LoanSpecifications.byReader(readerId)
                .and(LoanSpecifications.byActive(active));
        return loanRepository.findAll(spec).stream().map(LoanResponse::from).toList();
    }

    /** Просроченные: не возвращены, срок возврата раньше сегодняшнего дня. */
    @Transactional(readOnly = true)
    public List<LoanResponse> findOverdue() {
        return loanRepository.findByReturnDateIsNullAndDueDateBefore(LocalDate.now(clock))
                .stream().map(LoanResponse::from).toList();
    }
}
