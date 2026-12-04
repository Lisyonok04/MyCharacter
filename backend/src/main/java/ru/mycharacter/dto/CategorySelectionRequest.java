package ru.mycharacter.dto;

import java.util.List;

public record CategorySelectionRequest(
        List<String> categories,
        Long playerId
) {
}
