package kz.library.config;

import java.time.Clock;
import java.time.LocalDate;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import kz.library.entity.Author;
import kz.library.entity.Book;
import kz.library.entity.Loan;
import kz.library.entity.Reader;
import kz.library.repository.AuthorRepository;
import kz.library.repository.BookRepository;
import kz.library.repository.LoanRepository;
import kz.library.repository.ReaderRepository;

/**
 * Демо-данные для развёрнутой версии: включается переменной SEED_DEMO=true
 * и срабатывает только на пустой базе (существующие данные не трогает).
 */
@Component
@ConditionalOnProperty(name = "app.seed-demo", havingValue = "true")
public class DemoDataLoader implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataLoader.class);

    private final AuthorRepository authorRepository;
    private final BookRepository bookRepository;
    private final ReaderRepository readerRepository;
    private final LoanRepository loanRepository;
    private final Clock clock;

    public DemoDataLoader(AuthorRepository authorRepository, BookRepository bookRepository,
                          ReaderRepository readerRepository, LoanRepository loanRepository, Clock clock) {
        this.authorRepository = authorRepository;
        this.bookRepository = bookRepository;
        this.readerRepository = readerRepository;
        this.loanRepository = loanRepository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (authorRepository.count() > 0) {
            return;
        }
        Author abai = author("Абай Кунанбаев", 1845);
        Author auezov = author("Мухтар Ауэзов", 1897);
        Author tolstoy = author("Лев Толстой", 1828);
        Author martin = author("Роберт Мартин", 1952);
        Author bloch = author("Джошуа Блох", 1961);

        Book words = book("Слова назидания", "978-601-7000-01-1", 1918, 3, abai);
        Book path = book("Путь Абая", "978-601-7000-02-8", 1942, 4, auezov);
        book("Война и мир", "978-5-17-090335-2", 1869, 2, tolstoy);
        book("Анна Каренина", "978-5-17-087889-6", 1877, 2, tolstoy);
        Book clean = book("Чистый код", "978-5-4461-0960-9", 2008, 3, martin);
        book("Чистая архитектура", "978-5-4461-0772-8", 2017, 2, martin);
        book("Java. Эффективное программирование", "978-5-907144-34-8", 2018, 2, bloch);

        Reader aruzhan = reader("Аружан Сейтказы", "aruzhan@example.com", "+7 701 000 1101");
        Reader timur = reader("Тимур Абенов", "timur@example.com", "+7 702 000 2202");
        reader("Дана Ержанова", "dana@example.com", "+7 705 000 3303");

        LocalDate today = LocalDate.now(clock);
        loan(clean, aruzhan, today.minusDays(5), null);
        loan(path, aruzhan, today.minusDays(20), today.minusDays(8));
        loan(words, timur, today.minusDays(18), null);                 // просрочена: срок вышел 4 дня назад

        log.info("Демо-данные загружены: {} авторов, {} книг, {} читателей",
                authorRepository.count(), bookRepository.count(), readerRepository.count());
    }

    private Author author(String name, int year) {
        Author a = new Author();
        a.setFullName(name);
        a.setBirthYear(year);
        return authorRepository.save(a);
    }

    private Book book(String title, String isbn, int year, int copies, Author author) {
        Book b = new Book();
        b.setTitle(title);
        b.setIsbn(isbn);
        b.setPublishYear(year);
        b.setTotalCopies(copies);
        b.setAvailableCopies(copies);
        b.setAuthor(author);
        return bookRepository.save(b);
    }

    private Reader reader(String name, String email, String phone) {
        Reader r = new Reader();
        r.setFullName(name);
        r.setEmail(email);
        r.setPhone(phone);
        return readerRepository.save(r);
    }

    private void loan(Book book, Reader reader, LocalDate loanDate, LocalDate returnDate) {
        Loan l = new Loan();
        l.setBook(book);
        l.setReader(reader);
        l.setLoanDate(loanDate);
        l.setDueDate(loanDate.plusDays(14));
        l.setReturnDate(returnDate);
        loanRepository.save(l);
        if (returnDate == null) {
            book.setAvailableCopies(book.getAvailableCopies() - 1);
        }
    }
}
