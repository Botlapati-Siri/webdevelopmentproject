package com.iwms;

import com.iwms.dto.JwtResponse;
import com.iwms.dto.LoginRequest;
import com.iwms.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("local")
class AuthLoginTest {

    @Autowired
    private AuthService authService;

    @Test
    void adminLoginSucceedsWithSeedCredentials() {
        LoginRequest request = new LoginRequest();
        request.setUsername("admin");
        request.setPassword("admin123");

        JwtResponse response = authService.authenticateUser(request);

        assertEquals("admin", response.getUsername());
        assertEquals("ADMIN", response.getRole());
        assertNotNull(response.getToken());
    }

    @Test
    void employeeLoginSucceedsWithSeedCredentials() {
        LoginRequest request = new LoginRequest();
        request.setUsername("staff");
        request.setPassword("staff123");

        JwtResponse response = authService.authenticateUser(request);

        assertEquals("staff", response.getUsername());
        assertEquals("WAREHOUSE_STAFF", response.getRole());
        assertNotNull(response.getWarehouseId());
        assertNotNull(response.getToken());
    }

    @Test
    void invalidPasswordReturnsClearError() {
        LoginRequest request = new LoginRequest();
        request.setUsername("admin");
        request.setPassword("wrong-password");

        RuntimeException error = assertThrows(
                RuntimeException.class,
                () -> authService.authenticateUser(request));

        assertEquals("Invalid username or password", error.getMessage());
    }
}
