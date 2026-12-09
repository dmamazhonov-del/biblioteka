package kz.library.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import kz.library.entity.Reader;

public interface ReaderRepository extends JpaRepository<Reader, Long> {

    boolean existsByEmail(String email);

    boolean existsByEmailAndIdNot(String email, Long id);
}
