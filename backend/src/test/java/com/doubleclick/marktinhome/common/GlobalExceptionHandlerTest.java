package com.doubleclick.marktinhome.common;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;

import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    /** A MariaDB/MySQL error with the given vendor code, wrapped the way Spring and Hibernate wrap it. */
    private static DataIntegrityViolationException violation(String sqlState, int vendorCode) {
        return new DataIntegrityViolationException("could not execute statement",
                new RuntimeException("wrapper", new SQLException("boom", sqlState, vendorCode)));
    }

    @Test
    void foreignKeyAndUniqueViolationsAre409() throws Exception {
        // 1062 duplicate key, 1451/1452 FK parent/child, 1216/1217 the older FK child/parent codes.
        for (int code : new int[]{1062, 1451, 1452, 1216, 1217}) {
            ResponseEntity<ApiResponse<Object>> r = handler.handleIntegrity(violation("23000", code));
            assertEquals(409, r.getStatusCode().value(), String.valueOf(code));
            assertEquals("That conflicts with a recent change. Please try again.", r.getBody().message());
        }
    }

    @Test
    void otherIntegrityErrorsAre500() throws Exception {
        // 1048 column cannot be null, 1264 out of range, 1406 data too long.
        String[] states = {"23000", "22003", "22001"};
        int[] codes = {1048, 1264, 1406};
        for (int i = 0; i < codes.length; i++) {
            int code = codes[i];
            ResponseEntity<ApiResponse<Object>> r = handler.handleIntegrity(violation(states[i], code));
            assertEquals(500, r.getStatusCode().value(), String.valueOf(code));
            assertEquals("Something went wrong.", r.getBody().message());
        }
    }

    @Test
    void postgresStatesNoLongerCount() throws Exception {
        ResponseEntity<ApiResponse<Object>> r = handler.handleIntegrity(violation("23505", 0));
        assertEquals(500, r.getStatusCode().value());
    }
}
