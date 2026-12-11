package kz.library.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.ObjectMapper;

import kz.library.dto.BookRequest;
import kz.library.dto.BookResponse;
import kz.library.exception.ConflictException;
import kz.library.exception.NotFoundException;
import kz.library.service.BookService;

@WebMvcTest(BookController.class)
class BookControllerTest {

    private final MockMvc mockMvc;
    private final ObjectMapper objectMapper;

    @MockitoBean
    private BookService bookService;

    BookControllerTest(@Autowired MockMvc mockMvc, @Autowired ObjectMapper objectMapper) {
        this.mockMvc = mockMvc;
        this.objectMapper = objectMapper;
    }

    @Test
    @DisplayName("POST /api/books с корректными данными → 201 и JSON книги")
    void create_validRequest_returns201() throws Exception {
        BookRequest request = new BookRequest("Clean Code", "978-0132350884", 2008, 3, 1L);
        BookResponse response = new BookResponse(1L, "Clean Code", "978-0132350884", 2008, 3, 3, 1L, "Robert Martin");
        when(bookService.create(any(BookRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("Clean Code"))
                .andExpect(jsonPath("$.availableCopies").value(3));
    }

    @Test
    @DisplayName("POST /api/books с пустым названием и totalCopies=0 → 400 с описанием ошибки")
    void create_invalidRequest_returns400() throws Exception {
        BookRequest request = new BookRequest("", "978-0132350884", 2008, 0, 1L);

        mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.path").value("/api/books"))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    @DisplayName("POST /api/books с дублирующимся ISBN → 409")
    void create_duplicateIsbn_returns409() throws Exception {
        BookRequest request = new BookRequest("Clean Code", "978-0132350884", 2008, 3, 1L);
        when(bookService.create(any(BookRequest.class))).thenThrow(new ConflictException("ISBN уже существует"));

        mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @DisplayName("PATCH /api/books/1 (метод не поддерживается) → 405 в едином формате ошибки")
    void unsupportedMethod_returns405InUnifiedFormat() throws Exception {
        mockMvc.perform(patch("/api/books/1"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.error").value("Method Not Allowed"))
                .andExpect(jsonPath("$.path").value("/api/books/1"));
    }

    @Test
    @DisplayName("GET /api/books/99 несуществующая книга → 404")
    void findById_notFound_returns404() throws Exception {
        when(bookService.findById(99L)).thenThrow(new NotFoundException("Книга с id=99 не найдена"));

        mockMvc.perform(get("/api/books/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.path").value("/api/books/99"));
    }
}
