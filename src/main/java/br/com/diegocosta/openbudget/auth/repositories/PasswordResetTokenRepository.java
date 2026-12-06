package br.com.diegocosta.openbudget.auth.repositories;

import br.com.diegocosta.openbudget.auth.model.PasswordResetToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, UUID> {

    Optional<PasswordResetToken> findTopByUser_IdOrderByCreatedAtDesc(UUID userId);

    Optional<PasswordResetToken> findTopByUser_IdAndInvalidatedFalseAndUsedAtIsNullAndVerifiedAtIsNullOrderByCreatedAtDesc(UUID userId);

    Optional<PasswordResetToken> findByResetTokenHash(String resetTokenHash);

    @Modifying
    @Query("UPDATE PasswordResetToken t SET t.invalidated = true WHERE t.user.id = :userId AND t.invalidated = false")
    int invalidateActiveTokensByUserId(@Param("userId") UUID userId);
}
