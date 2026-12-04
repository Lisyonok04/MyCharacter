package ru.mycharacter.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.mycharacter.entity.DevelopmentBranchEntity;

import java.util.Collection;
import java.util.List;

public interface DevelopmentBranchRepository extends JpaRepository<DevelopmentBranchEntity, Long> {
    List<DevelopmentBranchEntity> findByIsActiveTrueOrderByIdAsc();
    List<DevelopmentBranchEntity> findByCodeIn(Collection<String> codes);
}
