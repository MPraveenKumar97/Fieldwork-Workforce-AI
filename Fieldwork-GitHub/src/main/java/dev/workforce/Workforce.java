package dev.workforce;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.bind.annotation.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

@SpringBootApplication
public class Workforce {
    public static void main(String[] args) {
        SpringApplication.run(Workforce.class, args);
    }

    static List<String[]> rows(String name) throws IOException {
        try (var in = new ClassPathResource(name+".txt").getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .filter(s -> !s.isBlank()).map(s -> s.split("\\|",-1)).toList();
        }
    }

    static String required(String value) {
        if (value == null || value.isBlank() || value.length()>2000)
            throw new IllegalArgumentException("Enter 1 to 2000 characters.");
        return value.strip();
    }
}

@RestControllerAdvice
class Errors {
    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(org.springframework.http.HttpStatus.BAD_REQUEST)
    Map<String,String> invalid(IllegalArgumentException e) {
        return Map.of("error", e.getMessage());
    }
}
