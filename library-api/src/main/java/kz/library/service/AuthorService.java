package kz.library.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import kz.library.dto.AuthorRequest;
import kz.library.dto.AuthorResponse;
import kz.library.entity.Author;
import kz.library.exception.ConflictException;
import kz.library.exception.NotFoundException;
import kz.library.repository.AuthorRepository;
import kz.library.repository.BookRepository;

@Service
public class AuthorService {

    private final AuthorRepository authorRepository;
    private final BookRepository bookRepository;

    public AuthorService(AuthorRepository authorRepository, BookRepository bookRepository) {
        this.authorRepository = authorRepository;
        this.bookRepository = bookRepository;
    }

    @Transactional
    public AuthorResponse create(AuthorRequest request) {
        Author author = new Author();
        author.setFullName(request.fullName());
        author.setBirthYear(request.birthYear());
        return AuthorResponse.from(authorRepository.save(author));
    }

    @Transactional(readOnly = true)
    public List<AuthorResponse> findAll() {
        return authorRepository.findAll().stream().map(AuthorResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public AuthorResponse findById(Long id) {
        return AuthorResponse.from(getEntity(id));
    }

    @Transactional
    public AuthorResponse update(Long id, AuthorRequest request) {
        Author author = getEntity(id);
        author.setFullName(request.fullName());
        author.setBirthYear(request.birthYear());
        return AuthorResponse.from(author);
    }

    @Transactional
    public void delete(Long id) {
        Author author = getEntity(id);
        if (bookRepository.existsByAuthorId(id)) {
            throw new ConflictException("Нельзя удалить автора с id=" + id + ": у него есть книги");
        }
        authorRepository.delete(author);
    }

    private Author getEntity(Long id) {
        return authorRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Автор с id=" + id + " не найден"));
    }
}
