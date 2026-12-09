package kz.library.dto;

import kz.library.entity.Author;

public record AuthorResponse(Long id, String fullName, Integer birthYear) {

    public static AuthorResponse from(Author author) {
        return new AuthorResponse(author.getId(), author.getFullName(), author.getBirthYear());
    }
}
