package com.kirinvx.mekanismsuperbworks.recipe;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * The only class that touches SBW's recipe implementation, using public read-only reflection.
 * Target: Superb Warfare 0.8.9 (Minecraft 1.20.1). No SBW class is linked at compile time or
 * packaged with this mod. The vanilla {@code Recipe.getResultItem(RegistryAccess)} call happens
 * in the builder through the ordinary Recipe interface, so it works in both dev and obfuscated
 * production runtimes; this adapter reads only public fields/getters.
 *
 * SBW 0.8.9 deserializes string-form inputs through {@code deserializeFromString}, which sets
 * {@code count} and the Ingredient but leaves {@code ingredientString} empty. For those inputs
 * this adapter falls back to the public {@code getIngredient()} getter and the vanilla public
 * {@code Ingredient.toJson()} representation ({"tag": ...} or {"item": ...}) purely to recover
 * the identifier. It never asks SBW to resolve or enumerate tag members and keeps using the
 * raw {@code count} field.
 */
public final class SbwRecipeAdapter {
    private static final String RECIPE_CLASS =
            "com.atsuishio.superbwarfare.recipe.vehicle.VehicleAssemblingRecipe";
    private static final String INGREDIENT_CLASS =
            "com.atsuishio.superbwarfare.recipe.vehicle.VehicleAssemblingIngredient";
    private static final String RESULT_CLASS =
            "com.atsuishio.superbwarfare.recipe.vehicle.VehicleAssemblingResult";

    private final Class<?> recipeClass;
    private final Class<?> ingredientClass;
    private final Field inputsField;
    private final Field resultField;
    private final Field entityTypeStringField;
    private final Method ingredientStringMethod;
    private final Method ingredientGetter;
    private final Field countField;

    private SbwRecipeAdapter(Class<?> recipeClass, Class<?> ingredientClass, Field inputsField,
                             Field resultField, Field entityTypeStringField,
                             Method ingredientStringMethod, Method ingredientGetter, Field countField) {
        this.recipeClass = recipeClass;
        this.ingredientClass = ingredientClass;
        this.inputsField = inputsField;
        this.resultField = resultField;
        this.entityTypeStringField = entityTypeStringField;
        this.ingredientStringMethod = ingredientStringMethod;
        this.ingredientGetter = ingredientGetter;
        this.countField = countField;
    }

    public static SbwRecipeAdapter create() throws ReflectiveOperationException, LinkageError {
        ClassLoader loader = SbwRecipeAdapter.class.getClassLoader();
        Class<?> recipeClass = Class.forName(RECIPE_CLASS, false, loader);
        Class<?> ingredientClass = Class.forName(INGREDIENT_CLASS, false, loader);
        Class<?> resultClass = Class.forName(RESULT_CLASS, false, loader);

        Field inputsField = recipeClass.getField("inputs");
        Field resultField = recipeClass.getField("result");
        Field entityTypeStringField = resultClass.getField("entityTypeString");
        Method ingredientStringMethod = ingredientClass.getMethod("getIngredientString");
        Method ingredientGetter = ingredientClass.getMethod("getIngredient");
        Field countField = ingredientClass.getField("count");

        requireType(inputsField, List.class, "VehicleAssemblingRecipe.inputs");
        requireType(resultField, resultClass, "VehicleAssemblingRecipe.result");
        requireType(entityTypeStringField, String.class, "VehicleAssemblingResult.entityTypeString");
        requireType(ingredientStringMethod, String.class, "VehicleAssemblingIngredient.getIngredientString()");
        requireType(ingredientGetter, Ingredient.class, "VehicleAssemblingIngredient.getIngredient()");
        requireType(countField, int.class, "VehicleAssemblingIngredient.count");

        return new SbwRecipeAdapter(recipeClass, ingredientClass, inputsField, resultField,
                entityTypeStringField, ingredientStringMethod, ingredientGetter, countField);
    }

    private static void requireType(Field field, Class<?> expected, String label) throws ReflectiveOperationException {
        if (!expected.isAssignableFrom(field.getType())) {
            throw new ReflectiveOperationException(label + " has unexpected type " + field.getType().getName()
                    + " (expected " + expected.getName() + ")");
        }
    }

    private static void requireType(Method method, Class<?> expectedReturn, String label)
            throws ReflectiveOperationException {
        if (!expectedReturn.isAssignableFrom(method.getReturnType())) {
            throw new ReflectiveOperationException(label + " has unexpected return type "
                    + method.getReturnType().getName());
        }
    }

    /**
     * Returns the public result.entity string for a vehicle recipe. Returns null or an empty
     * string for non-entity results (result.item entries), which the caller excludes.
     */
    public String readEntityResult(Object recipe) throws ReflectiveOperationException {
        if (!recipeClass.isInstance(recipe)) {
            throw new ReflectiveOperationException("recipe is not " + RECIPE_CLASS + " (" + recipe.getClass().getName() + ")");
        }
        Object result = resultField.get(recipe);
        if (result == null) {
            return null;
        }
        Object rawEntityType = entityTypeStringField.get(result);
        if (rawEntityType == null) {
            return null;
        }
        if (!(rawEntityType instanceof String text)) {
            throw new ReflectiveOperationException("result.entityTypeString is not a string");
        }
        return text;
    }

    /**
     * Reads raw input strings and integer counts in list order. No Ingredient or tag member
     * collections are constructed by SBW during this read.
     */
    public List<RawInput> readInputs(Object recipe) throws ReflectiveOperationException {
        if (!recipeClass.isInstance(recipe)) {
            throw new ReflectiveOperationException("recipe is not " + RECIPE_CLASS);
        }
        Object rawInputs = inputsField.get(recipe);
        if (!(rawInputs instanceof List<?> inputs)) {
            throw new ReflectiveOperationException("VehicleAssemblingRecipe.inputs is null or not a List");
        }
        List<RawInput> result = new ArrayList<>(inputs.size());
        for (Object input : inputs) {
            if (!ingredientClass.isInstance(input)) {
                throw new ReflectiveOperationException("unexpected element in inputs: "
                        + (input == null ? "null" : input.getClass().getName()));
            }
            Object rawString = ingredientStringMethod.invoke(input);
            if (!(rawString instanceof String ingredientString)) {
                throw new ReflectiveOperationException("getIngredientString() returned null or a non-string");
            }
            int count = countField.getInt(input);
            Ingredient blankStringFallback = null;
            if (ingredientString.isBlank()) {
                Object rawIngredient = ingredientGetter.invoke(input);
                if (!(rawIngredient instanceof Ingredient ingredient)) {
                    throw new ReflectiveOperationException("getIngredient() returned null or a non-Ingredient");
                }
                blankStringFallback = ingredient;
            }
            result.add(resolveInput(ingredientString, count, blankStringFallback));
        }
        return List.copyOf(result);
    }

    /**
     * Shared non-blank / blank-fallback input resolution used by {@link #readInputs(Object)}.
     * Non-blank raw strings are returned verbatim (the SBW 0.8.9 grammar is parsed later by the
     * single count contract). Blank strings recover exactly one item/tag token from the vanilla
     * Ingredient JSON metadata; the raw count field is always preserved unchanged.
     */
    static RawInput resolveInput(String ingredientString, int rawCount, Ingredient blankStringFallback)
            throws ReflectiveOperationException {
        if (ingredientString == null) {
            throw new ReflectiveOperationException("getIngredientString() returned null");
        }
        if (!ingredientString.isBlank()) {
            return new RawInput(ingredientString, rawCount);
        }
        if (blankStringFallback == null) {
            throw new ReflectiveOperationException("getIngredient() returned null or a non-Ingredient");
        }
        String token = tokenFromIngredient(blankStringFallback);
        if (token == null) {
            throw new ReflectiveOperationException("getIngredient().toJson() did not contain exactly one item/tag");
        }
        return new RawInput(token, rawCount);
    }

    /**
     * Recovers a single item/tag token from the vanilla public Ingredient JSON form. This reads
     * only Ingredient.Value metadata; it does not call getItems() or enumerate tag members.
     */
    private static String tokenFromIngredient(Ingredient ingredient) {
        JsonElement json = ingredient.toJson();
        if (json.isJsonArray()) {
            JsonArray array = json.getAsJsonArray();
            if (array.size() != 1) {
                return null;
            }
            json = array.get(0);
        }
        if (!json.isJsonObject()) {
            return null;
        }
        JsonObject object = json.getAsJsonObject();
        if (object.has("tag") && object.get("tag").isJsonPrimitive()) {
            return "#" + object.get("tag").getAsString();
        }
        if (object.has("item") && object.get("item").isJsonPrimitive()) {
            return object.get("item").getAsString();
        }
        return null;
    }

    public record RawInput(String ingredientString, int count) {
    }
}
