package com.contactapp.contactmanager;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contactapp.contactmanager.dto.AuthResponse;
import com.contactapp.contactmanager.dto.ChangePasswordRequest;
import com.contactapp.contactmanager.dto.RegisterRequest;
import com.contactapp.contactmanager.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

/** INTEGRATION test with real tokens: after a password change, tokens made earlier must be refused. */
@SpringBootTest
@Transactional // undo all database changes after the test
class TokenRevocationIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private AuthService authService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void changingThePasswordCancelsOlderTokens() throws Exception {
        AuthResponse before = authService.register(
                new RegisterRequest("Ali", "revoke@test.com", null, "Secret123"));
        expectStatus(before.token(), 200);

        AuthResponse after = authService.changePassword(before.user().id(),
                new ChangePasswordRequest("Secret123", "NewSecret456"));

        expectStatus(before.token(), 401);
        expectStatus(after.token(), 200);
    }

    private void expectStatus(String token, int expected) throws Exception {
        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().is(expected));
    }
}
