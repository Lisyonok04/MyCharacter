package ru.mycharacter.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.mycharacter.api.models.BranchProgressDto;
import ru.mycharacter.api.models.CharacterProfileResponse;
import ru.mycharacter.api.models.PlayerStatDto;
import ru.mycharacter.dto.BranchCatalogItemDto;
import ru.mycharacter.entity.DevelopmentBranchEntity;
import ru.mycharacter.entity.PlayerBranchEntity;
import ru.mycharacter.entity.PlayerEntity;
import ru.mycharacter.helper.BranchMappingHelper;
import ru.mycharacter.helper.CharacterFormulaHelper;
import ru.mycharacter.repository.DevelopmentBranchRepository;
import ru.mycharacter.repository.PlayerBranchRepository;
import ru.mycharacter.repository.PlayerRepository;
import ru.mycharacter.repository.PlayerStatRepository;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CharacterService {

    private static final Long DEFAULT_PLAYER_ID = 1L;
    private static final int MAX_SELECTED_BRANCHES = 3;

    private final PlayerRepository playerRepository;
    private final PlayerStatRepository playerStatRepository;
    private final PlayerBranchRepository playerBranchRepository;
    private final DevelopmentBranchRepository developmentBranchRepository;

    @Transactional(readOnly = true)
    public CharacterProfileResponse getCharacterProfile(Long playerId) {
        PlayerEntity player = playerRepository.findById(playerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Player not found"));

        List<PlayerStatDto> stats = playerStatRepository.findByPlayerId(playerId)
                .stream()
                .map(stat -> new PlayerStatDto(
                        stat.getStatCode(),
                        stat.getStatName(),
                        stat.getCurrentValue(),
                        stat.getCurrentXp()
                ))
                .toList();

        List<BranchProgressDto> branches = playerBranchRepository.findByPlayerId(playerId)
                .stream()
                .map(pb -> new BranchProgressDto(
                        pb.getBranch().getId(),
                        pb.getBranch().getCode(),
                        pb.getBranch().getName(),
                        pb.getBranchLevel(),
                        pb.getBranchXp()
                ))
                .toList();

        int nextLevelXp = CharacterFormulaHelper.calculateNextLevelXp(player.getLevel());

        return new CharacterProfileResponse(
                player.getId(),
                player.getNickname(),
                player.getCharacterName(),
                player.getLevel(),
                player.getTotalXp(),
                nextLevelXp,
                player.getCurrentStreak(),
                stats,
                branches
        );
    }

    @Transactional(readOnly = true)
    public List<BranchCatalogItemDto> getAvailableBranches(Long playerId) {
        Long resolvedPlayerId = playerId != null ? playerId : DEFAULT_PLAYER_ID;
        if (!playerRepository.existsById(resolvedPlayerId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Player not found");
        }

        Map<Long, PlayerBranchEntity> playerBranchesByBranchId = playerBranchRepository.findByPlayerId(resolvedPlayerId)
                .stream()
                .collect(Collectors.toMap(pb -> pb.getBranch().getId(), Function.identity()));

        return developmentBranchRepository.findByIsActiveTrueOrderByIdAsc()
                .stream()
                .map(branch -> {
                    PlayerBranchEntity playerBranch = playerBranchesByBranchId.get(branch.getId());
                    return new BranchCatalogItemDto(
                            branch.getId(),
                            BranchMappingHelper.toFrontendId(branch.getCode()),
                            branch.getCode(),
                            branch.getName(),
                            BranchMappingHelper.getIcon(branch.getCode()),
                            branch.getDescription(),
                            playerBranch != null ? playerBranch.getBranchLevel() : 0,
                            playerBranch != null ? playerBranch.getBranchXp() : 0,
                            playerBranch != null
                    );
                })
                .toList();
    }

    @Transactional
    public CharacterProfileResponse updatePlayerCategories(Long playerId, List<String> categories) {
        Long resolvedPlayerId = playerId != null ? playerId : DEFAULT_PLAYER_ID;
        if (!playerRepository.existsById(resolvedPlayerId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Player not found");
        }

        if (categories == null || categories.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Необходимо выбрать хотя бы один путь развития");
        }

        List<String> requestedCodes = categories.stream()
                .map(BranchMappingHelper::toBranchCode)
                .filter(code -> !code.isBlank())
                .distinct()
                .toList();

        if (requestedCodes.isEmpty() || requestedCodes.size() > MAX_SELECTED_BRANCHES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Можно выбрать от 1 до 3 путей развития");
        }

        List<DevelopmentBranchEntity> matchedBranches = developmentBranchRepository.findByCodeIn(requestedCodes);
        Map<String, DevelopmentBranchEntity> branchByCode = matchedBranches.stream()
                .collect(Collectors.toMap(DevelopmentBranchEntity::getCode, Function.identity()));

        for (String code : requestedCodes) {
            if (!branchByCode.containsKey(code)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Неизвестная ветка развития: " + code);
            }
        }

        Set<Long> desiredBranchIds = matchedBranches.stream()
                .map(DevelopmentBranchEntity::getId)
                .collect(Collectors.toSet());

        List<PlayerBranchEntity> existing = playerBranchRepository.findByPlayerId(resolvedPlayerId);
        List<PlayerBranchEntity> toDelete = existing.stream()
                .filter(pb -> !desiredBranchIds.contains(pb.getBranch().getId()))
                .toList();

        if (!toDelete.isEmpty()) {
            playerBranchRepository.deleteAll(toDelete);
            playerBranchRepository.flush();
        }

        Set<Long> keptBranchIds = existing.stream()
                .map(pb -> pb.getBranch().getId())
                .filter(desiredBranchIds::contains)
                .collect(Collectors.toSet());

        for (String code : requestedCodes) {
            DevelopmentBranchEntity branch = branchByCode.get(code);
            if (!keptBranchIds.contains(branch.getId())) {
                PlayerBranchEntity newBranch = new PlayerBranchEntity();
                newBranch.setPlayerId(resolvedPlayerId);
                newBranch.setBranch(branch);
                newBranch.setBranchLevel(1);
                newBranch.setBranchXp(0);
                playerBranchRepository.save(newBranch);
            }
        }

        return getCharacterProfile(resolvedPlayerId);
    }
}