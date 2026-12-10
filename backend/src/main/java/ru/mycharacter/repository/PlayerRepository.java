package ru.mycharacter.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import ru.mycharacter.entity.PlayerEntity;

import java.util.Optional;

public interface PlayerRepository extends JpaRepository<PlayerEntity, Long> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PlayerEntity p where p.id = :id")
    Optional<PlayerEntity> lockById(Long id);

    Optional<PlayerEntity> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByNicknameIgnoreCase(String nickname);

    /** Обнуляет прогресс всех аккаунтов (для /dev/reset), сами аккаунты и их пароли остаются. */
    @Modifying(clearAutomatically = true)
    @Query("""
            update PlayerEntity p
            set p.level = 1, p.totalXp = 0, p.currentStreak = 0, p.lastActiveDate = null
            """)
    int resetAllProgress();
}