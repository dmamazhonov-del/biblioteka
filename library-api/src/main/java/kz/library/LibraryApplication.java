package kz.library;

import java.time.Clock;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class LibraryApplication {

    public static void main(String[] args) {
        SpringApplication.run(LibraryApplication.class, args);
    }

    /**
     * Часы вынесены в бин, чтобы в unit-тестах можно было «зафиксировать» текущую дату
     * (dueDate = сегодня + 14 дней, просрочка и т.д.).
     */
    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
