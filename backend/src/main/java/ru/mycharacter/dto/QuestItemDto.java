package ru.mycharacter.dto;

import java.util.List;

public record QuestItemDto(
        Long id,
        Long branchId,
        String branchCode,
        String categoryTitle,
        String icon,
        String title,
        String description,
        Integer difficulty,
        Integer xpReward,
        boolean completed,
        List<QuestStatRewardDto> stats
) {
}
