
package ru.mycharacter.helper;

import java.util.Locale;
import java.util.Map;

public final class BranchMappingHelper {

    private static final Map<String, String> FRONTEND_TO_BRANCH_CODE = Map.ofEntries(
            Map.entry("sport", "FITNESS"),
            Map.entry("fitness", "FITNESS"),
            Map.entry("languages", "LANGUAGES"),
            Map.entry("science", "SCIENCE"),
            Map.entry("cooking", "COOKING"),
            Map.entry("music", "MUSIC"),
            Map.entry("coding", "IT"),
            Map.entry("it", "IT"),
            Map.entry("mindfulness", "MINDFULNESS")
    );

    private static final Map<String, String> BRANCH_CODE_TO_FRONTEND_ID = Map.ofEntries(
            Map.entry("FITNESS", "sport"),
            Map.entry("LANGUAGES", "languages"),
            Map.entry("SCIENCE", "science"),
            Map.entry("COOKING", "cooking"),
            Map.entry("MUSIC", "music"),
            Map.entry("IT", "coding"),
            Map.entry("MINDFULNESS", "mindfulness")
    );

    private static final Map<String, String> BRANCH_ICONS = Map.ofEntries(
            Map.entry("FITNESS", "🏋️"),
            Map.entry("LANGUAGES", "🗣️"),
            Map.entry("SCIENCE", "🔬"),
            Map.entry("COOKING", "🍽️"),
            Map.entry("MUSIC", "🎹"),
            Map.entry("IT", "💻"),
            Map.entry("MINDFULNESS", "🧘")
    );

    private BranchMappingHelper() {
    }

    public static String toBranchCode(String categoryIdOrCode) {
        if (categoryIdOrCode == null || categoryIdOrCode.isBlank()) {
            return "";
        }
        String normalized = categoryIdOrCode.trim().toLowerCase(Locale.ROOT);
        return FRONTEND_TO_BRANCH_CODE.getOrDefault(normalized, categoryIdOrCode.trim().toUpperCase(Locale.ROOT));
    }

    public static String toFrontendId(String branchCode) {
        if (branchCode == null) {
            return "";
        }
        return BRANCH_CODE_TO_FRONTEND_ID.getOrDefault(
                branchCode.toUpperCase(Locale.ROOT),
                branchCode.toLowerCase(Locale.ROOT)
        );
    }

    public static String getIcon(String branchCode) {
        if (branchCode == null) {
            return "📜";
        }
        return BRANCH_ICONS.getOrDefault(branchCode.toUpperCase(Locale.ROOT), "📜");
    }
}
