package ru.mycharacter.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.mycharacter.entity.PlayerBranchEntity;

import java.util.List;
import java.util.Optional;

public interface PlayerBranchRepository extends JpaRepository<PlayerBranchEntity, Long> {

    @EntityGraph(attributePaths = {"branch"})
    List<PlayerBranchEntity> findByPlayerId(Long playerId);

    @EntityGraph(attributePaths = {"branch"})
    List<PlayerBranchEntity> findByPlayerIdAndSelectedTrue(Long playerId);

    Optional<PlayerBranchEntity> findByPlayerIdAndBranchIdAndSelectedTrue(Long playerId, Long branchId);
}
