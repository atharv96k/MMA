package in.master.moneymanager.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import in.master.moneymanager.entity.ProfileEntity;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ProfileRepository extends JpaRepository<ProfileEntity, Long> {

    //select * from tbl_profiles where email = ?
    Optional<ProfileEntity> findByEmail(String email);

    boolean existsByEmail(String email);

    //select * from tbl_profiles where activation_token = ?
    Optional<ProfileEntity> findByActivationToken(String activationToken);

    List<ProfileEntity> findByIsGuestTrueAndCreatedAtBefore(LocalDateTime cutoff);
}
