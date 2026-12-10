package ru.mycharacter.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import ru.mycharacter.entity.PlayerStatEntity;

import java.util.List;
import java.util.Optional;

public interface PlayerStatRepository extends JpaRepository<PlayerStatEntity, Long> {
    List<PlayerStatEntity> findByPlayerId(Long playerId);

    Optional<PlayerStatEntity> findByPlayerIdAndStatCode(Long playerId, String statCode);

    /** Возвращает все характеристики к стартовым значениям (для /dev/reset). */
    @Modifying(clearAutomatically = true)
    @Query("""
            update PlayerStatEntity s
            set s.currentValue = 1, s.currentXp = 0
            """)
    int resetAllProgress();
}
