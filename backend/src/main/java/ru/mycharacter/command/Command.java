package ru.mycharacter.command;

import java.util.List;

/** Only the gateway constructs commands. The broker carries a UUID, never a JWT or request body. */
public record Command(Type type, Long playerId, Long questId, List<Long> branches,
                      String nickname, String characterName) {
    public enum Type { CREATE, SELECT, QUEST, TASK, RESET }

    public static Command create(String nickname, String characterName) {
        return new Command(Type.CREATE, null, null, null, nickname, characterName);
    }

    public static Command select(Long player, List<Long> branches) {
        return new Command(Type.SELECT, player, null, branches, null, null);
    }

    public static Command complete(Type type, Long player, Long quest) {
        return new Command(type, player, quest, null, null, null);
    }

    public static Command reset() {
        return new Command(Type.RESET, null, null, null, null, null);
    }
}
