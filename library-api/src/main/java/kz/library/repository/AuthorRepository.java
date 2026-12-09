package kz.library.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import kz.library.entity.Author;

public interface AuthorRepository extends JpaRepository<Author, Long> {
}
