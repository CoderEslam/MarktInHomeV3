package com.doubleclick.marktinhome.common;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;

import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    private static DataIntegrityViolationException violation(String sqlState) {
        return new DataIntegrityViolationException("could not execute statement",
                new RuntimeException("wrapper", new SQLException("boom", sqlState)));
    }

    @Test
    void foreignKeyAndUniqueViolationsAre409() throws Exception {
        for (String state : new String[]{"23001", "23503", "23505"}) {
            ResponseEntity<ApiResponse<Object>> r = handler.handleIntegrity(violation(state));
            assertEquals(409, r.getStatusCode().value(), state);
            assertEquals("That conflicts with a recent change. Please try again.", r.getBody().message());
        }
    }

    @Test
    void numericOverflowNeverBecomes409() throws Exception {
        for (String state : new String[]{"22003", "22001"}) {
            ResponseEntity<ApiResponse<Object>> r = handler.handleIntegrity(violation(state));
            assertEquals(500, r.getStatusCode().value(), state);
            assertEquals("Something went wrong.", r.getBody().message());
        }
    }
}
