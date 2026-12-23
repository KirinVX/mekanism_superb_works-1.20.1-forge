package com.kirinvx.mekanismsuperbworks.recipe;

/**
 * Single WP7/C-07 count contract for raw SBW inputs and fallback token extraction:
 * <ul>
 *   <li>The raw count field is always the integer count of the SBW ingredient object; non-positive
 *       raw count fields make the recipe invalid (in real SBW a non-blank string with an explicit
 *       count sets this field to max(1, countDigits)).</li>
 *   <li>If the ingredient string contains an explicit decimal count (including "0", which SBW maps
 *       to 1), that parsed count is authoritative. The raw count field is never multiplied by or
 *       added to the string count.</li>
 *   <li>If the string has no explicit count (bare token or fallback token recovered from
 *       {@code getIngredient().toJson()}), the raw count field is the count. Thus non-blank raw
 *       strings and blank-string JSON fallback produce the same item/tag + count when the SBW
 *       object has the semantically equivalent count field (normal real SBW deserialization).</li>
 * </ul>
 */
public final class SbwIngredientContract {
    private SbwIngredientContract() {
    }

    public record NormalizedInput(int count, boolean tag, String resourceLocation) {
    }

    public static NormalizedInput normalize(String rawIngredientString, int rawCountField)
            throws IngredientAmountParser.IngredientFormatException {
        IngredientAmountParser.ParsedIngredient parsed = IngredientAmountParser.parse(rawIngredientString);
        if (rawCountField <= 0) {
            throw new IngredientAmountParser.IngredientFormatException(
                    "raw count field must be positive (got " + rawCountField + ")");
        }
        int count = parsed.explicitCount() ? parsed.count() : rawCountField;
        if (count <= 0) {
            throw new IngredientAmountParser.IngredientFormatException(
                    "normalized ingredient count must be positive (got " + count + ")");
        }
        return new NormalizedInput(count, parsed.tag(), parsed.resourceLocation());
    }
}
