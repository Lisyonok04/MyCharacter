package ru.mycharacter.dto;

/** Итоги сброса демо-состояния: сколько аккаунтов обнулено и что удалено. */
public record DevResetResponse(
        int playersReset,
        long questCompletionsDeleted,
        long playerBranchesDeleted
) {
}
