package kz.library.dto;

import kz.library.entity.Reader;

public record ReaderResponse(Long id, String fullName, String email, String phone) {

    public static ReaderResponse from(Reader reader) {
        return new ReaderResponse(reader.getId(), reader.getFullName(), reader.getEmail(), reader.getPhone());
    }
}
