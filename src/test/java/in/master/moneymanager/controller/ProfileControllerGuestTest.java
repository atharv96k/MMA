package in.master.moneymanager.controller;

import in.master.moneymanager.dto.ProfileDTO;
import in.master.moneymanager.service.ProfileService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProfileControllerGuestTest {

    @Mock private ProfileService profileService;
    @InjectMocks private ProfileController profileController;

    @Test
    void guestLoginShouldReturnJwtAndGuestProfile() {
        ProfileDTO guest = ProfileDTO.builder()
                .id(99L).email("guest-demo@demo.local").fullName("Demo Guest").isGuest(true).build();
        when(profileService.createGuestSession()).thenReturn(Map.of("token", "guest-jwt", "user", guest));

        ResponseEntity<Map<String, Object>> response = profileController.guestLogin();

        assertEquals(200, response.getStatusCode().value());
        assertEquals("guest-jwt", response.getBody().get("token"));
        ProfileDTO returnedUser = (ProfileDTO) response.getBody().get("user");
        assertTrue(returnedUser.getIsGuest());
    }
}
