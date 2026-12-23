package com.kirinvx.mekanismsuperbworks.recipe;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.Config;
import com.kirinvx.mekanismsuperbworks.config.SafeTomlParser;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Strict parser for the six tag-selection keys of an InstantUnify 1.0.0 common config.
 * Any missing key, wrong type, invalid regex/list mode or malformed alternatives group makes
 * the entire external snapshot unusable (the caller then uses default tag selection).
 */
public final class UnifyConfigParser {
    private static final String KEY_BLACKLIST = "blacklist";
    private static final String KEY_WHITELIST = "whitelist";
    private static final String KEY_LIST_MODE = "listMode";
    private static final String KEY_PREFERRED_MODS = "preferredMods";
    private static final String KEY_BLACKLIST_MODS = "blacklistMods";
    private static final String KEY_ALTERNATIVES = "alternatives";

    private UnifyConfigParser() {
    }

    public static UnifyConfig parse(String text) throws UnifyConfigException {
        CommentedConfig root;
        try {
            root = SafeTomlParser.parse(text);
        } catch (SafeTomlParser.GuardException exception) {
            throw new UnifyConfigException(exception.getMessage());
        }
        if (root == null) {
            throw new UnifyConfigException("TOML parser returned no configuration");
        }

        String listModeText = stringValue(root, KEY_LIST_MODE);
        UnifyConfig.ListMode listMode;
        try {
            listMode = UnifyConfig.ListMode.valueOf(listModeText);
        } catch (IllegalArgumentException exception) {
            throw new UnifyConfigException("unknown listMode '" + listModeText + "'");
        }

        // Structural validation of both list keys stays strict, but only lists actually needed by
        // listMode are regex-validated/compiled (no work or malicious-pattern risk for unused lists).
        List<String> blacklistStrings = stringList(root, KEY_BLACKLIST);
        List<String> whitelistStrings = stringList(root, KEY_WHITELIST);
        List<Pattern> blacklist = switch (listMode) {
            case USE_BLACKLIST, USE_BOTH_LISTS -> compilePatterns(blacklistStrings, KEY_BLACKLIST);
            default -> List.of();
        };
        List<Pattern> whitelist = switch (listMode) {
            case USE_WHITELIST, USE_BOTH_LISTS -> compilePatterns(whitelistStrings, KEY_WHITELIST);
            default -> List.of();
        };

        List<String> preferredMods = namespacedStrings(stringList(root, KEY_PREFERRED_MODS), KEY_PREFERRED_MODS);
        Set<String> blacklistMods = new LinkedHashSet<>(
                namespacedStrings(stringList(root, KEY_BLACKLIST_MODS), KEY_BLACKLIST_MODS));
        List<List<String>> alternatives = alternatives(root);

        return new UnifyConfig(blacklist, whitelist, listMode, preferredMods, blacklistMods, alternatives);
    }

    private static Object required(Config config, String key) throws UnifyConfigException {
        if (!config.contains(key)) {
            throw new UnifyConfigException("missing key '" + key + "'");
        }
        return config.get(key);
    }

    private static String stringValue(Config config, String key) throws UnifyConfigException {
        Object raw = required(config, key);
        if (!(raw instanceof String value)) {
            throw new UnifyConfigException("key '" + key + "' must be a string");
        }
        return value;
    }

    private static List<String> stringList(Config config, String key) throws UnifyConfigException {
        Object raw = required(config, key);
        if (!(raw instanceof List<?> list)) {
            throw new UnifyConfigException("key '" + key + "' must be an array of strings");
        }
        List<String> result = new ArrayList<>();
        for (Object element : list) {
            if (!(element instanceof String value)) {
                throw new UnifyConfigException("key '" + key + "' contains a non-string element");
            }
            result.add(value);
        }
        return result;
    }

    private static List<Pattern> compilePatterns(List<String> patterns, String key) throws UnifyConfigException {
        if (patterns.size() > RegexSafety.MAX_PATTERNS_PER_LIST) {
            throw new UnifyConfigException("key '" + key + "' has " + patterns.size()
                    + " regexes, exceeding maximum " + RegexSafety.MAX_PATTERNS_PER_LIST);
        }
        List<Pattern> compiled = new ArrayList<>();
        for (String pattern : patterns) {
            if (pattern.isEmpty()) {
                throw new UnifyConfigException("key '" + key + "' contains an empty regex");
            }
            String unsafe = RegexSafety.problem(pattern);
            if (unsafe != null) {
                throw new UnifyConfigException("key '" + key + "' has unsafe regex '" + pattern + "': " + unsafe);
            }
            try {
                compiled.add(Pattern.compile(pattern));
            } catch (PatternSyntaxException exception) {
                throw new UnifyConfigException("key '" + key + "' has invalid regex '" + pattern + "': "
                        + exception.getDescription());
            }
        }
        return compiled;
    }

    private static List<String> namespacedStrings(List<String> values, String key) throws UnifyConfigException {
        List<String> result = new ArrayList<>();
        for (String value : values) {
            if (value.isBlank() || value.indexOf(':') >= 0) {
                throw new UnifyConfigException("key '" + key + "' contains an invalid namespace '" + value + "'");
            }
            result.add(value);
        }
        return result;
    }

    private static List<List<String>> alternatives(Config config) throws UnifyConfigException {
        Object raw = required(config, KEY_ALTERNATIVES);
        if (!(raw instanceof List<?> outer)) {
            throw new UnifyConfigException("key 'alternatives' must be an array of string arrays");
        }
        List<List<String>> result = new ArrayList<>();
        for (Object groupRaw : outer) {
            if (!(groupRaw instanceof List<?> group) || group.size() < 2) {
                throw new UnifyConfigException("alternatives contains an invalid group (expected at least two words)");
            }
            List<String> words = new ArrayList<>();
            for (Object wordRaw : group) {
                if (!(wordRaw instanceof String word) || word.isEmpty()) {
                    throw new UnifyConfigException("alternatives contains a non-string or empty word");
                }
                if (!words.contains(word)) {
                    words.add(word);
                }
            }
            if (words.size() < 2) {
                throw new UnifyConfigException("alternatives group needs at least two distinct words");
            }
            result.add(List.copyOf(words));
        }
        return result;
    }

    public static final class UnifyConfigException extends Exception {
        private static final long serialVersionUID = 1L;

        public UnifyConfigException(String message) {
            super(message);
        }
    }
}
