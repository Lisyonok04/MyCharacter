package ru.mycharacter.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import ru.mycharacter.entity.PlayerEntity;

import java.util.Optional;

public interface PlayerRepository extends JpaRepository<PlayerEntity, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PlayerEntity p where p.id = :id")
    Optional<PlayerEntity> lockById(Long id);

    Optional<PlayerEntity> findByOidcIssuerAndOidcSubject(String issuer, String subject);

    @Modifying
    @Query(value = """
            INSERT INTO mc.players (oidc_issuer, oidc_subject, character_name)
            VALUES (:issuer, :subject, :name)
            ON CONFLICT (oidc_issuer, oidc_subject) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(String issuer, String subject, String name);

    /** Обнуляет прогресс всех аккаунтов для демонстрационного стенда. */
    @Modifying(clearAutomatically = true)
    @Query("""
            update PlayerEntity p
            set p.level = 1, p.totalXp = 0, p.currentStreak = 0, p.lastActiveDate = null
            """)
    int resetAllProgress();
}
