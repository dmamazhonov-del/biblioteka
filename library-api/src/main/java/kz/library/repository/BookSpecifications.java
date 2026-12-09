package kz.library.repository;

import org.springframework.data.jpa.domain.Specification;

import kz.library.entity.Book;

/** Необязательные фильтры для списка книг. Если фильтр не задан, условие не добавляется. */
public final class BookSpecifications {

    private BookSpecifications() {
    }

    public static Specification<Book> titleContains(String title) {
        return (root, query, cb) -> {
            if (title == null || title.isBlank()) {
                return null;
            }
            return cb.like(cb.lower(root.<String>get("title")), "%" + title.trim().toLowerCase() + "%");
        };
    }

    public static Specification<Book> hasAuthor(Long authorId) {
        return (root, query, cb) -> {
            if (authorId == null) {
                return null;
            }
            return cb.equal(root.get("author").get("id"), authorId);
        };
    }
}
