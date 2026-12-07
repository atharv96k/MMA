package in.master.moneymanager.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GlobalExceptionHandlerTest {

    @Test
    void responseStatusExceptionPreservesForbiddenStatus() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        HttpServletRequest request = new MockHttpServletRequest();
        ResponseStatusException exception = new ResponseStatusException(
                HttpStatus.FORBIDDEN, "Email reports are unavailable for guest accounts");

        assertEquals(HttpStatus.FORBIDDEN,
                handler.handleResponseStatusException(exception, request).getStatusCode());
    }
}
