package br.com.diegocosta.openbudget.auth.repositories;

import br.com.diegocosta.openbudget.auth.model.EmailVerificationToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface EmailVerificationTokenRepository extends JpaRepository<EmailVerificationToken, UUID> {

    Optional<EmailVerificationToken> findTopByUser_IdOrderByCreatedAtDesc(UUID userId);

    Optional<EmailVerificationToken> findTopByUser_IdAndInvalidatedFalseAndVerifiedAtIsNullOrderByCreatedAtDesc(UUID userId);

    @Modifying
    @Query("UPDATE EmailVerificationToken t SET t.invalidated = true WHERE t.user.id = :userId AND t.invalidated = false")
    int invalidateActiveTokensByUserId(@Param("userId") UUID userId);
}
