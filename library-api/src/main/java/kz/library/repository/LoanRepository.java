package kz.library.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import kz.library.entity.Loan;

public interface LoanRepository extends JpaRepository<Loan, Long>, JpaSpecificationExecutor<Loan> {

    // Количество невозвращённых книг у читателя (правило 2)
    long countByReaderIdAndReturnDateIsNull(Long readerId);

    // Есть ли у читателя просроченная невозвращённая выдача (правило 3)
    boolean existsByReaderIdAndReturnDateIsNullAndDueDateBefore(Long readerId, LocalDate today);

    // Сколько экземпляров книги сейчас на руках (правило 6)
    long countByBookIdAndReturnDateIsNull(Long bookId);

    // Есть ли невозвращённые выдачи (правило 8)
    boolean existsByBookIdAndReturnDateIsNull(Long bookId);

    boolean existsByReaderIdAndReturnDateIsNull(Long readerId);

    // Перед удалением книги/читателя чистим уже закрытую историю выдач, иначе внешний ключ не даст удалить
    void deleteByBookId(Long bookId);

    void deleteByReaderId(Long readerId);

    // Список просроченных: не возвращена и срок уже прошёл
    @EntityGraph(attributePaths = {"book", "reader"})
    List<Loan> findByReturnDateIsNullAndDueDateBefore(LocalDate today);

    @Override
    @EntityGraph(attributePaths = {"book", "reader"})
    List<Loan> findAll(Specification<Loan> spec);

    @Override
    @EntityGraph(attributePaths = {"book", "reader"})
    Optional<Loan> findById(Long id);
}
