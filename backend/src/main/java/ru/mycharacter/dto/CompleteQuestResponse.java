package ru.mycharacter.dto;

public record CompleteQuestResponse(
        Long questId,
        Integer xpEarned,
        Integer level,
        Integer totalXp,
        Integer nextLevelXp,
        Integer currentStreak
) {
}
