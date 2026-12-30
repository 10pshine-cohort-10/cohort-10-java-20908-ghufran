package com.contactapp.contactmanager.controller;

import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import static org.assertj.core.api.Assertions.assertThat;
import com.contactapp.contactmanager.repository.UserRepository;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contactapp.contactmanager.config.JwtConfig;
import com.contactapp.contactmanager.config.SecurityConfig;
import com.contactapp.contactmanager.dto.ContactResponse;
import com.contactapp.contactmanager.exception.ResourceNotFoundException;
import com.contactapp.contactmanager.service.ContactService;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * CONTROLLER test. @WebMvcTest starts only the web layer (controllers, security, exception handler).
 * The service is a mock. MockMvc sends fake HTTP requests without starting a real server.
 */
@WebMvcTest(ContactController.class)
@Import({SecurityConfig.class, JwtConfig.class})
class ContactControllerTest {

    private static final String VALID_JSON = """
            {"firstName":"Ali","lastName":"Khan","phones":[{"phone":"03001234567","label":"home"}]}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean // the real JwtDecoder looks up the token version here
    private UserRepository userRepository;

    @MockitoBean
    private ContactService contactService;

    // pretend we are logged in as user 7
    private static RequestPostProcessor loggedIn() {
        return jwt().jwt(token -> token.subject("7"));
    }

    private static ContactResponse response() {
        return new ContactResponse(1L, "Ali", "Khan", null, LocalDateTime.now(), null, null, List.of(), List.of());
    }

    @Test
    void requestsWithoutATokenAreRejected() throws Exception {
        mockMvc.perform(get("/api/contacts")).andExpect(status().isUnauthorized());
        verifyNoInteractions(contactService);
    }

    @Test
    void listPassesTheTokensUserIdAndLimitsThePageSize() throws Exception {
        PageRequest expected = PageRequest.of(0, 50, Sort.by("firstName", "lastName", "id"));
        when(contactService.list(7L, "ali", expected)).thenReturn(new PageImpl<>(List.of(response()), expected, 1));

        mockMvc.perform(get("/api/contacts?search=ali&page=-3&size=999").with(loggedIn()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].firstName").value("Ali"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void createReturns201() throws Exception {
        when(contactService.create(eq(7L), any())).thenReturn(response());

        mockMvc.perform(post("/api/contacts").with(loggedIn())
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void createWithBadPhoneReturns400WithFieldMessage() throws Exception {
        String badJson = """
                {"firstName":"Ali","lastName":"Khan","phones":[{"phone":"abc","label":"home"}]}
                """;

        mockMvc.perform(post("/api/contacts").with(loggedIn())
                        .contentType(MediaType.APPLICATION_JSON).content(badJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors['phones[0].phone']").exists());
        verifyNoInteractions(contactService);
    }

    @Test
    void emptyPhoneAlwaysSaysRequired() throws Exception {
        String emptyPhone = """
                {"firstName":"Ali","lastName":"Khan","phones":[{"phone":"","label":"home"}]}
                """;

        mockMvc.perform(post("/api/contacts").with(loggedIn())
                        .contentType(MediaType.APPLICATION_JSON).content(emptyPhone))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors['phones[0].phone']").value("Phone number is required"));
    }

    @Test
    void nullEmailOrPhoneEntriesReturn400() throws Exception {
        String badJson = """
                {"firstName":"Ali","lastName":"Khan","emails":[null],"phones":[null]}
                """;

        mockMvc.perform(post("/api/contacts").with(loggedIn())
                        .contentType(MediaType.APPLICATION_JSON).content(badJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors['emails[0]']").value("Email entry must not be null"))
                .andExpect(jsonPath("$.fieldErrors['phones[0]']").value("Phone entry must not be null"));
        verifyNoInteractions(contactService);
    }

    @Test
    void wrongHttpMethodReturns405WithTheAllowHeader() throws Exception {
        mockMvc.perform(delete("/api/contacts").with(loggedIn()))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().exists("Allow"));
    }

    @Test
    void aHugePageNumberIsLimited() throws Exception {
        when(contactService.list(any(), any(), any())).thenReturn(Page.empty());

        mockMvc.perform(get("/api/contacts?page=2147483647&size=50").with(loggedIn()))
                .andExpect(status().isOk());

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(contactService).list(any(), any(), pageable.capture());
        assertThat(pageable.getValue().getOffset()).isLessThanOrEqualTo(Integer.MAX_VALUE);
    }

    @Test
    void emailWithAnEmptyDomainPartIsRejected() throws Exception {
        String badEmail = """
                {"firstName":"Ali","lastName":"Khan","emails":[{"email":"a@b..com","label":"work"}],
                 "phones":[{"phone":"03001234567","label":"home"}]}
                """;

        mockMvc.perform(post("/api/contacts").with(loggedIn())
                        .contentType(MediaType.APPLICATION_JSON).content(badEmail))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors['emails[0].email']").exists());
    }

    @Test
    void brokenJsonReturns400() throws Exception {
        mockMvc.perform(post("/api/contacts").with(loggedIn())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"firstName\":"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void missingContactReturns404() throws Exception {
        when(contactService.get(7L, 99L)).thenThrow(new ResourceNotFoundException("Contact not found"));

        mockMvc.perform(get("/api/contacts/99").with(loggedIn()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Contact not found"));
    }

    @Test
    void textInsteadOfIdReturns400() throws Exception {
        mockMvc.perform(get("/api/contacts/abc").with(loggedIn())).andExpect(status().isBadRequest());
    }

    @Test
    void unexpectedErrorsReturn500WithoutInternalDetails() throws Exception {
        when(contactService.get(7L, 1L)).thenThrow(new IllegalStateException("secret internal detail"));

        mockMvc.perform(get("/api/contacts/1").with(loggedIn()))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("Something went wrong. Please try again later."));
    }

    @Test
    void updateReturns200() throws Exception {
        when(contactService.update(eq(7L), eq(1L), any())).thenReturn(response());

        mockMvc.perform(put("/api/contacts/1").with(loggedIn())
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_JSON))
                .andExpect(status().isOk());
    }

    @Test
    void deleteReturns204() throws Exception {
        mockMvc.perform(delete("/api/contacts/1").with(loggedIn())).andExpect(status().isNoContent());
        verify(contactService).delete(7L, 1L);
    }

    @Test
    void deletingSomeoneElsesContactReturns404() throws Exception {
        doThrow(new ResourceNotFoundException("Contact not found")).when(contactService).delete(7L, 2L);

        mockMvc.perform(delete("/api/contacts/2").with(loggedIn())).andExpect(status().isNotFound());
    }

    @Test
    void trashAndRestoreWork() throws Exception {
        when(contactService.listTrash(7L)).thenReturn(List.of(response()));
        when(contactService.restore(7L, 1L)).thenReturn(response());

        mockMvc.perform(get("/api/contacts/trash").with(loggedIn()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].firstName").value("Ali"));
        mockMvc.perform(post("/api/contacts/1/restore").with(loggedIn())).andExpect(status().isOk());
    }
}
