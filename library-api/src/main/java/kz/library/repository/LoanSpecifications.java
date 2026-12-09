package kz.library.repository;

import org.springframework.data.jpa.domain.Specification;

import kz.library.entity.Loan;

/** Необязательные фильтры для списка выдач: readerId и active. */
public final class LoanSpecifications {

    private LoanSpecifications() {
    }

    public static Specification<Loan> byReader(Long readerId) {
        return (root, query, cb) -> {
            if (readerId == null) {
                return null;
            }
            return cb.equal(root.get("reader").get("id"), readerId);
        };
    }

    // active=true → returnDate IS NULL, active=false → returnDate IS NOT NULL
    public static Specification<Loan> byActive(Boolean active) {
        return (root, query, cb) -> {
            if (active == null) {
                return null;
            }
            return active ? cb.isNull(root.get("returnDate")) : cb.isNotNull(root.get("returnDate"));
        };
    }
}
