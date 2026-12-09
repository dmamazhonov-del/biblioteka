package kz.library.dto;

import java.time.LocalDate;

import kz.library.entity.Loan;

public record LoanResponse(Long id, Long bookId, String bookTitle, Long readerId, String readerName,
                           LocalDate loanDate, LocalDate dueDate, LocalDate returnDate) {

    public static LoanResponse from(Loan loan) {
        return new LoanResponse(
                loan.getId(),
                loan.getBook().getId(),
                loan.getBook().getTitle(),
                loan.getReader().getId(),
                loan.getReader().getFullName(),
                loan.getLoanDate(),
                loan.getDueDate(),
                loan.getReturnDate());
    }
}
