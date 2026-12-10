package ru.mycharacter.dto;

public record BranchCatalogItemDto(
        Long id,
        String frontendId,
        String code,
        String name,
        String icon,
        String description,
        Integer branchLevel,
        Integer branchXp,
        boolean selected
) {
}
