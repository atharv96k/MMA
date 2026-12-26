package in.master.moneymanager.service;

import in.master.moneymanager.dto.AuthDTO;
import in.master.moneymanager.dto.ProfileDTO;
import in.master.moneymanager.dto.RegisterProfileRequest;
import in.master.moneymanager.entity.ProfileEntity;
import in.master.moneymanager.exception.DuplicateResourceException;
import in.master.moneymanager.exception.InvalidCredentialsException;
import in.master.moneymanager.repository.ProfileRepository;
import in.master.moneymanager.util.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProfileServiceTest {

    @Mock private ProfileRepository profileRepository;
    @Mock private EmailService emailService;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AuthenticationManager authenticationManager;
    @Mock private JwtUtil jwtUtil;
    @Mock private GuestDemoService guestDemoService;
    @InjectMocks private ProfileService profileService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(profileService, "activationURL", "https://app.example.com");
    }

    @Test
    void registerProfileShouldHashPasswordGenerateTokenAndSendEmail() {
        RegisterProfileRequest dto = new RegisterProfileRequest();
        dto.setFullName("Test User");
        dto.setEmail("test@example.com");
        dto.setPassword("plain-password");
        dto.setProfileImageUrl("https://images.example.com/profile.png");
        when(passwordEncoder.encode("plain-password")).thenReturn("hashed-password");
        when(profileRepository.save(any(ProfileEntity.class))).thenAnswer(invocation -> {
            ProfileEntity entity = invocation.getArgument(0);
            assertNull(entity.getId());
            assertNull(entity.getCreatedAt());
            assertNull(entity.getUpdatedAt());
            assertFalse(entity.getIsGuest());
            assertFalse(entity.getIsActive());
            assertEquals("https://images.example.com/profile.png", entity.getProfileImageUrl());
            entity.setId(1L);
            entity.setActivationToken("activation-token");
            return entity;
        });

        ProfileDTO result = profileService.registerProfile(dto);

        assertEquals("test@example.com", result.getEmail());
        verify(passwordEncoder).encode("plain-password");
        verify(emailService).sendHtmlEmail(eq("test@example.com"), eq("Verify your Money Manager account"),
                contains("activate?token="));
    }

    @Test
    void registerProfileShouldRejectDuplicateEmail() {
        RegisterProfileRequest request = new RegisterProfileRequest();
        request.setFullName("Test User");
        request.setEmail("test@example.com");
        request.setPassword("plain-password");
        when(profileRepository.existsByEmail("test@example.com")).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> profileService.registerProfile(request));

        verify(profileRepository, never()).save(any(ProfileEntity.class));
        verify(emailService, never()).sendHtmlEmail(anyString(), anyString(), anyString());
    }

    @Test
    void registerProfileShouldMapConcurrentDuplicateEmailToConflict() {
        RegisterProfileRequest request = new RegisterProfileRequest();
        request.setFullName("Test User");
        request.setEmail("test@example.com");
        request.setPassword("plain-password");
        when(profileRepository.existsByEmail("test@example.com")).thenReturn(false, true);
        when(passwordEncoder.encode("plain-password")).thenReturn("hashed-password");
        when(profileRepository.save(any(ProfileEntity.class)))
                .thenThrow(new org.springframework.dao.DataIntegrityViolationException("duplicate email"));

        assertThrows(DuplicateResourceException.class, () -> profileService.registerProfile(request));
        verify(emailService, never()).sendHtmlEmail(anyString(), anyString(), anyString());
    }

    @Test
    void createGuestSessionShouldCreateActiveGuestAndSeedDemoData() {
        ReflectionTestUtils.setField(profileService, "guestModeEnabled", true);
        when(passwordEncoder.encode(anyString())).thenReturn("hashed-random-password");
        when(profileRepository.save(any(ProfileEntity.class))).thenAnswer(invocation -> {
            ProfileEntity entity = invocation.getArgument(0);
            entity.setId(99L);
            return entity;
        });
        when(jwtUtil.generateToken(anyString())).thenReturn("guest-jwt");

        var result = profileService.createGuestSession();

        assertEquals("guest-jwt", result.get("token"));
        ProfileDTO user = (ProfileDTO) result.get("user");
        assertTrue(user.getIsGuest());
        assertTrue(user.getEmail().startsWith("guest-"));
        verify(guestDemoService).seedDemoData(argThat(profile ->
                profile.getIsGuest() && profile.getIsActive()));
    }

    @Test
    void activateProfileShouldActivateMatchingToken() {
        ProfileEntity profile = ProfileEntity.builder().id(1L).activationToken("valid-token").isActive(false).build();
        when(profileRepository.findByActivationToken("valid-token")).thenReturn(Optional.of(profile));

        assertTrue(profileService.activateProfile("valid-token"));
        assertTrue(profile.getIsActive());
        verify(profileRepository).save(profile);
    }

    @Test
    void activateProfileShouldReturnFalseForUnknownToken() {
        when(profileRepository.findByActivationToken("bad-token")).thenReturn(Optional.empty());

        assertFalse(profileService.activateProfile("bad-token"));
        verify(profileRepository, never()).save(any());
    }

    @Test
    void authenticateAndGenerateTokenShouldReturnTokenAndUser() {
        AuthDTO auth = AuthDTO.builder().email("test@example.com").password("password").build();
        ProfileEntity profile = ProfileEntity.builder().id(1L).email("test@example.com").fullName("Test User").build();
        Authentication authentication = mock(Authentication.class);
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class))).thenReturn(authentication);
        when(jwtUtil.generateToken("test@example.com")).thenReturn("jwt-token");
        when(profileRepository.findByEmail("test@example.com")).thenReturn(Optional.of(profile));

        var result = profileService.authenticateAndGenerateToken(auth);

        assertEquals("jwt-token", result.get("token"));
        assertNotNull(result.get("user"));
    }

    @Test
    void authenticateAndGenerateTokenShouldRejectInvalidCredentials() {
        AuthDTO auth = AuthDTO.builder().email("bad@example.com").password("wrong").build();
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new RuntimeException("bad credentials"));

        assertThrows(InvalidCredentialsException.class,
                () -> profileService.authenticateAndGenerateToken(auth));
        verify(jwtUtil, never()).generateToken(anyString());
    }

    @Test
    void getCurrentProfileShouldUseAuthenticatedEmail() {
        Authentication authentication = mock(Authentication.class);
        when(authentication.getName()).thenReturn("test@example.com");
        SecurityContextHolder.getContext().setAuthentication(authentication);
        ProfileEntity profile = ProfileEntity.builder().id(1L).email("test@example.com").build();
        when(profileRepository.findByEmail("test@example.com")).thenReturn(Optional.of(profile));

        assertEquals(profile, profileService.getCurrentProfile());
        SecurityContextHolder.clearContext();
    }
}
