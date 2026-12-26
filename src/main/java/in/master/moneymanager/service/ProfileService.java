package in.master.moneymanager.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import in.master.moneymanager.dto.AuthDTO;
import in.master.moneymanager.dto.ProfileDTO;
import in.master.moneymanager.dto.RegisterProfileRequest;
import in.master.moneymanager.entity.ProfileEntity;
import in.master.moneymanager.exception.DuplicateResourceException;
import in.master.moneymanager.exception.InvalidCredentialsException;
import in.master.moneymanager.repository.ProfileRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import in.master.moneymanager.util.JwtUtil;

import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ProfileService {

	private final ProfileRepository profileRepository;
	private final EmailService emailService;
	private final PasswordEncoder passwordEncoder;
	private final AuthenticationManager authenticationManager;
	private final JwtUtil jwtUtil;
	private final GuestDemoService guestDemoService;

	@Value("${app.activation.url}")
	private String activationURL;

	@Value("${guest.mode.enabled:true}")
	private boolean guestModeEnabled;

	public Map<String, Object> createGuestSession() {
		if (!guestModeEnabled) {
			throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Guest mode is disabled");
		}

		String guestId = UUID.randomUUID().toString();
		String email = "guest-" + guestId + "@demo.local";
		ProfileEntity guest = ProfileEntity.builder()
				.fullName("Demo Guest")
				.email(email)
				.password(passwordEncoder.encode(UUID.randomUUID().toString()))
				.isActive(true)
				.isGuest(true)
				.build();
		guest = profileRepository.save(guest);
		guestDemoService.seedDemoData(guest);

		String token = jwtUtil.generateToken(email);
		return Map.of("token", token, "user", toDTO(guest));
	}

	public ProfileDTO registerProfile(RegisterProfileRequest request) {
		if (profileRepository.existsByEmail(request.getEmail())) {
			throw new DuplicateResourceException("Email is already registered");
		}

		ProfileEntity newProfile = ProfileEntity.builder()
				.fullName(request.getFullName())
				.email(request.getEmail())
				.password(passwordEncoder.encode(request.getPassword()))
				.profileImageUrl(request.getProfileImageUrl())
				.isActive(false)
				.isGuest(false)
				.build();
		newProfile.setActivationToken(UUID.randomUUID().toString());
		try {
			newProfile = profileRepository.save(newProfile);
		} catch (DataIntegrityViolationException exception) {
			if (profileRepository.existsByEmail(request.getEmail())) {
				throw new DuplicateResourceException("Email is already registered");
			}
			throw exception;
		}
		
		String activationLink = activationURL + "/api/v1.0/activate?token=" + newProfile.getActivationToken();

		String subject = "Verify your Money Manager account";

		emailService.sendHtmlEmail(newProfile.getEmail(), subject, activationLink);
		return toDTO(newProfile);
	}

	public ProfileDTO toDTO(ProfileEntity profileEntity) {
		return ProfileDTO.builder().id(profileEntity.getId()).fullName(profileEntity.getFullName())
				.email(profileEntity.getEmail()).profileImageUrl(profileEntity.getProfileImageUrl())
				.isGuest(Boolean.TRUE.equals(profileEntity.getIsGuest()))
				.createdAt(profileEntity.getCreatedAt()).updatedAt(profileEntity.getUpdatedAt()).build();
	}

	public boolean activateProfile(String activationToken) {
		return profileRepository.findByActivationToken(activationToken).map(profile -> {
			profile.setIsActive(true);
			profileRepository.save(profile);
			return true;
		}).orElse(false);
	}

	public boolean isAccountActive(String email) {
		return profileRepository.findByEmail(email).map(ProfileEntity::getIsActive).orElse(false);
	}

	public ProfileEntity getCurrentProfile() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		return profileRepository.findByEmail(authentication.getName()).orElseThrow(
				() -> new UsernameNotFoundException("Profile not found with email: " + authentication.getName()));
	}

	public ProfileDTO getPublicProfile(String email) {
		ProfileEntity currentUser = null;
		if (email == null) {
			currentUser = getCurrentProfile();
		} else {
			currentUser = profileRepository.findByEmail(email)
					.orElseThrow(() -> new UsernameNotFoundException("Profile not found with email: " + email));
		}

		return ProfileDTO.builder().id(currentUser.getId()).fullName(currentUser.getFullName())
				.email(currentUser.getEmail()).profileImageUrl(currentUser.getProfileImageUrl())
				.isGuest(Boolean.TRUE.equals(currentUser.getIsGuest()))
				.createdAt(currentUser.getCreatedAt()).updatedAt(currentUser.getUpdatedAt()).build();
	}

	public Map<String, Object> authenticateAndGenerateToken(AuthDTO authDTO) {
		try {
			authenticationManager
					.authenticate(new UsernamePasswordAuthenticationToken(authDTO.getEmail(), authDTO.getPassword()));
			// Generate JWT token
			String token = jwtUtil.generateToken(authDTO.getEmail());
			return Map.of("token", token, "user", getPublicProfile(authDTO.getEmail()));
		} catch (Exception e) {
			throw new InvalidCredentialsException("Invalid email or password");
		}
	}
}
