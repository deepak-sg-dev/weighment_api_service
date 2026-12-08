package com.suguna.weighment_api_service.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.suguna.weighment_api_service.config.ApiResponseProperties;
import com.suguna.weighment_api_service.dto.common.CommonApiResponse;
import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;

class GlobalExceptionHandlerMaskTest {

    @Test
    void maskedDatabaseError_hidesOracleText() {
        GlobalExceptionHandler handler = handler(true);
        DataRetrievalFailureException ex = new DataRetrievalFailureException(
                "query failed",
                new SQLException("ORA-00942: table or view APPS.SUG_MAI_BIRDS does not exist"));

        CommonApiResponse<Void> body = handler.handleDataAccess(ex, request()).getBody();

        assertEquals("Database operation failed", body.getMessage());
        assertTrue(body.getDetails().isEmpty());
        assertFalse(String.valueOf(body.getDetails()).contains("ORA-00942"));
        assertFalse(body.getMessage().contains("SUG_MAI_BIRDS"));
    }

    @Test
    void unmaskedDatabaseError_keepsOracleText() {
        GlobalExceptionHandler handler = handler(false);
        SQLException sql = new SQLException("ORA-00942: table or view does not exist");
        DataRetrievalFailureException ex = new DataRetrievalFailureException("query failed", sql);

        CommonApiResponse<Void> body = handler.handleDataAccess(ex, request()).getBody();

        assertEquals(sql.getMessage(), body.getMessage());
        assertEquals(sql.getMessage(), body.getDetails().get("databaseMessage"));
    }

    @Test
    void maskedUnexpectedError_omitsCauseType() {
        GlobalExceptionHandler handler = handler(true);
        Exception ex = new Exception("jdbc:oracle:thin:@10.4.1.25:1541/PROD");

        ResponseEntity<CommonApiResponse<Void>> response = handler.handleUnexpected(ex, request());
        CommonApiResponse<Void> body = response.getBody();

        assertEquals("Internal server error", body.getMessage());
        assertTrue(body.getDetails().isEmpty());
        assertFalse(body.getMessage().contains("10.4.1.25"));
    }

    private static GlobalExceptionHandler handler(boolean mask) {
        ApiResponseProperties properties = new ApiResponseProperties();
        properties.setMaskInternalErrors(mask);
        properties.setIncludeTimestamp(false);
        properties.setIncludePath(false);
        return new GlobalExceptionHandler(properties);
    }

    private static WebRequest request() {
        return new ServletWebRequest(new MockHttpServletRequest());
    }
}
