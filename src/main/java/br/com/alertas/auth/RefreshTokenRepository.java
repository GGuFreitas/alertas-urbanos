package br.com.alertas.auth;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    /** Trava a linha: duas renovações simultâneas com o mesmo token não podem dar certo as duas. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @Modifying
    @Query("UPDATE RefreshToken t SET t.revogadoEm = :agora WHERE t.sessaoId = :sessaoId AND t.revogadoEm IS NULL")
    void revogarSessao(UUID sessaoId, Instant agora);

    @Modifying
    @Query("DELETE FROM RefreshToken t WHERE t.expiraEm < :limite")
    int apagarExpiradosAntesDe(Instant limite);
}
