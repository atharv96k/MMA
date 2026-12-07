package in.master.moneymanager.security;

import io.jsonwebtoken.MalformedJwtException;
import in.master.moneymanager.util.JwtUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JwtRequestFilterTest {

    @Test
    void malformedBearerTokenReturnsUnauthorized() throws Exception {
        UserDetailsService userDetailsService = mock(UserDetailsService.class);
        JwtUtil jwtUtil = mock(JwtUtil.class);
        when(jwtUtil.extractUsername("invalid-token"))
                .thenThrow(new MalformedJwtException("Invalid JWT"));
        JwtRequestFilter filter = new JwtRequestFilter(userDetailsService, jwtUtil);
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        request.addHeader("Authorization", "Bearer invalid-token");
        FilterChain chain = (servletRequest, servletResponse) -> {
            throw new AssertionError("Invalid bearer token must not reach the application");
        };

        filter.doFilter(request, response, chain);

        assertEquals(HttpServletResponse.SC_UNAUTHORIZED, response.getStatus());
        SecurityContextHolder.clearContext();
    }
}
