package com.kirinvx.mekanismsuperbworks.recipe;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses the raw SBW assembling input string without touching SBW classes, aligned with the
 * verified Superb Warfare 0.8.9 VehicleAssemblingIngredient grammar:
 * {@code ^(?<count>(\d+)?)\s*(x\s*)?(?<prefix>#?)(?<id>\w+:\S+)$}.
 * Examples: "2 #tag", "2x #tag", "2 x #tag", "8#tag", "14superbwarfare:motor", "0 #tag" (count 1),
 * bare item/tag tokens. Count is {@code max(1, countDigits)}; missing count is implicit (count 1)
 * and the caller's raw count field supplies the actual amount for fallback/bare tokens. Leading
 * whitespace before a count-less token is consumed by the SBW separator, not treated as a count.
 * Resource-location syntax is validated later by the Minecraft adapter.
 */
public final class IngredientAmountParser {
    private static final Pattern ENTRY = Pattern.compile(
            "^(\\d+)?\\s*(x\\s*)?(#?)(\\w+:\\S+)\\z");

    private IngredientAmountParser() {
    }

    public static ParsedIngredient parse(String raw) throws IngredientFormatException {
        if (raw == null) {
            throw new IngredientFormatException("ingredient string is null");
        }
        Matcher matcher = ENTRY.matcher(raw);
        if (!matcher.matches()) {
            throw new IngredientFormatException("malformed ingredient string: '" + abbreviate(raw) + "'");
        }

        int count = 1;
        boolean explicitCount = false;
        String countText = matcher.group(1);
        if (countText != null) {
            long parsed;
            try {
                parsed = Long.parseLong(countText);
            } catch (NumberFormatException exception) {
                throw new IngredientFormatException("ingredient count is not a decimal long: '"
                        + abbreviate(countText) + "'");
            }
            if (parsed > Integer.MAX_VALUE) {
                throw new IngredientFormatException("ingredient count exceeds integer range: " + parsed);
            }
            // SBW 0.8.9: count = max(1, countString.toInt()); an explicit zero means one.
            count = parsed <= 0L ? 1 : (int) parsed;
            explicitCount = true;
        }

        boolean tag = "#".equals(matcher.group(3));
        String resourceLocation = matcher.group(4);
        if (resourceLocation.isEmpty()) {
            throw new IngredientFormatException("ingredient identifier is empty");
        }
        return new ParsedIngredient(count, tag, resourceLocation, explicitCount);
    }

    private static String abbreviate(String value) {
        return value.length() <= 80 ? value : value.substring(0, 77) + "...";
    }

    public record ParsedIngredient(int count, boolean tag, String resourceLocation, boolean explicitCount) {
    }

    public static final class IngredientFormatException extends Exception {
        private static final long serialVersionUID = 1L;

        public IngredientFormatException(String message) {
            super(message);
        }
    }
}
