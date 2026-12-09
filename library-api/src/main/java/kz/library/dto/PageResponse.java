package kz.library.dto;

import java.util.List;

import org.springframework.data.domain.Page;

/** Собственный формат страницы, чтобы не отдавать наружу внутренний PageImpl от Spring. */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }
}
