package ru.mycharacter.dto;

public record QuestStatRewardDto(
        String statCode,
        String statName,
        Integer pointsReward
) {
}