package in.master.moneymanager.controller;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import in.master.moneymanager.dto.ProfileDTO;
import in.master.moneymanager.dto.RegisterProfileRequest;
import in.master.moneymanager.exception.DuplicateResourceException;
import in.master.moneymanager.exception.GlobalExceptionHandler;
import in.master.moneymanager.service.ProfileService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class ProfileControllerRegistrationTest {

    private ProfileService profileService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        profileService = mock(ProfileService.class);
        ObjectMapper objectMapper = new ObjectMapper()
                .findAndRegisterModules()
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(new ProfileController(profileService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .build();
    }

    @Test
    void registerShouldIgnoreClientSuppliedIdentityAndReturnCreated() throws Exception {
        when(profileService.registerProfile(any(RegisterProfileRequest.class)))
                .thenReturn(ProfileDTO.builder().id(17L).email("new@example.com").fullName("New User").build());

        mockMvc.perform(post("/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "id": 5,
                                  "createdAt": "2000-01-01T00:00:00",
                                  "isGuest": true,
                                  "fullName": "New User",
                                  "email": "new@example.com",
                                  "password": "secure-password",
                                  "profileImageUrl": "https://images.example.com/avatar.png"
                                }
                                """))
                .andExpect(status().isCreated());

        var requestCaptor = org.mockito.ArgumentCaptor.forClass(RegisterProfileRequest.class);
        verify(profileService).registerProfile(requestCaptor.capture());
        assertEquals("New User", requestCaptor.getValue().getFullName());
        assertEquals("new@example.com", requestCaptor.getValue().getEmail());
        assertEquals("https://images.example.com/avatar.png", requestCaptor.getValue().getProfileImageUrl());
    }

    @Test
    void registerShouldReturnBadRequestForInvalidFields() throws Exception {
        mockMvc.perform(post("/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":" ","email":"not-an-email","password":""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.fullName").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists());

        verifyNoInteractions(profileService);
    }

    @Test
    void registerShouldReturnConflictForDuplicateEmail() throws Exception {
        when(profileService.registerProfile(any(RegisterProfileRequest.class)))
                .thenThrow(new DuplicateResourceException("Email is already registered"));

        mockMvc.perform(post("/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Existing User","email":"existing@example.com","password":"password"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Email is already registered"));
    }
}
