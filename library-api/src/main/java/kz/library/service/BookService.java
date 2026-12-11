package kz.library.service;

import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import kz.library.dto.BookRequest;
import kz.library.dto.BookResponse;
import kz.library.dto.PageResponse;
import kz.library.entity.Author;
import kz.library.entity.Book;
import kz.library.exception.BadRequestException;
import kz.library.exception.ConflictException;
import kz.library.exception.NotFoundException;
import kz.library.repository.AuthorRepository;
import kz.library.repository.BookRepository;
import kz.library.repository.BookSpecifications;
import kz.library.repository.LoanRepository;

@Service
public class BookService {

    // Разрешённые поля сортировки (иначе неверное имя поля привело бы к ошибке 500)
    private static final Set<String> SORT_FIELDS =
            Set.of("id", "title", "isbn", "publishYear", "totalCopies", "availableCopies");

    private final BookRepository bookRepository;
    private final AuthorRepository authorRepository;
    private final LoanRepository loanRepository;

    public BookService(BookRepository bookRepository, AuthorRepository authorRepository,
                       LoanRepository loanRepository) {
        this.bookRepository = bookRepository;
        this.authorRepository = authorRepository;
        this.loanRepository = loanRepository;
    }

    @Transactional
    public BookResponse create(BookRequest request) {
        if (bookRepository.existsByIsbn(request.isbn())) {                       // правило 7
            throw new ConflictException("Книга с ISBN " + request.isbn() + " уже существует");
        }
        Author author = getAuthor(request.authorId());

        Book book = new Book();
        book.setTitle(request.title());
        book.setIsbn(request.isbn());
        book.setPublishYear(request.publishYear());
        book.setTotalCopies(request.totalCopies());
        book.setAvailableCopies(request.totalCopies());                          // новая книга: все экземпляры свободны
        book.setAuthor(author);
        return BookResponse.from(bookRepository.save(book));
    }

    @Transactional(readOnly = true)
    public PageResponse<BookResponse> findAll(String title, Long authorId, Pageable pageable) {
        validateSort(pageable);
        Specification<Book> spec = BookSpecifications.titleContains(title)
                .and(BookSpecifications.hasAuthor(authorId));
        Page<BookResponse> page = bookRepository.findAll(spec, pageable).map(BookResponse::from);
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public BookResponse findById(Long id) {
        return BookResponse.from(getBook(id));
    }

    @Transactional
    public BookResponse update(Long id, BookRequest request) {
        // Строка книги блокируется так же, как при выдаче/возврате: иначе параллельная выдача
        // могла бы изменить число экземпляров между подсчётом onLoan и пересчётом availableCopies.
        Book book = bookRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new NotFoundException("Книга с id=" + id + " не найдена"));
        if (bookRepository.existsByIsbnAndIdNot(request.isbn(), id)) {           // правило 7
            throw new ConflictException("Книга с ISBN " + request.isbn() + " уже существует");
        }
        Author author = getAuthor(request.authorId());

        // правило 6: нельзя поставить totalCopies меньше, чем экземпляров сейчас на руках
        long onLoan = loanRepository.countByBookIdAndReturnDateIsNull(id);
        if (request.totalCopies() < onLoan) {
            throw new BadRequestException("totalCopies не может быть меньше количества выданных экземпляров ("
                    + onLoan + ")");
        }

        book.setTitle(request.title());
        book.setIsbn(request.isbn());
        book.setPublishYear(request.publishYear());
        book.setTotalCopies(request.totalCopies());
        book.setAvailableCopies(request.totalCopies() - (int) onLoan);           // пересчёт свободных экземпляров
        book.setAuthor(author);
        return BookResponse.from(book);
    }

    @Transactional
    public void delete(Long id) {
        Book book = getBook(id);
        if (loanRepository.existsByBookIdAndReturnDateIsNull(id)) {              // правило 8
            throw new ConflictException("Нельзя удалить книгу с id=" + id + ": есть невозвращённые выдачи");
        }
        loanRepository.deleteByBookId(id);                                       // только закрытая история выдач
        bookRepository.delete(book);
    }

    private Book getBook(Long id) {
        return bookRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Книга с id=" + id + " не найдена"));
    }

    private Author getAuthor(Long authorId) {
        return authorRepository.findById(authorId)
                .orElseThrow(() -> new NotFoundException("Автор с id=" + authorId + " не найден"));
    }

    private void validateSort(Pageable pageable) {
        pageable.getSort().forEach(order -> {
            if (!SORT_FIELDS.contains(order.getProperty())) {
                throw new BadRequestException("Сортировка по полю '" + order.getProperty()
                        + "' не поддерживается. Доступные поля: " + SORT_FIELDS);
            }
        });
    }
}
