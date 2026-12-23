package com.kirinvx.mekanismsuperbworks.recipe;

import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.regex.Pattern;

/**
 * Immutable read-only snapshot of the InstantUnify tags/list-mode settings used for D03
 * representative selection. This project does not call any InstantUnify class.
 */
public final class UnifyConfig {
    public enum ListMode {
        USE_WHITELIST,
        USE_BLACKLIST,
        USE_BOTH_LISTS,
        USE_NO_LIST
    }

    private final List<Pattern> blacklist;
    private final List<Pattern> whitelist;
    private final ListMode listMode;
    private final List<String> preferredMods;
    private final Set<String> blacklistMods;
    private final List<List<String>> alternatives;

    public UnifyConfig(List<Pattern> blacklist, List<Pattern> whitelist, ListMode listMode,
                       List<String> preferredMods, Set<String> blacklistMods,
                       List<List<String>> alternatives) {
        this.blacklist = List.copyOf(blacklist);
        this.whitelist = List.copyOf(whitelist);
        this.listMode = listMode;
        this.preferredMods = List.copyOf(preferredMods);
        this.blacklistMods = Set.copyOf(blacklistMods);
        this.alternatives = alternatives.stream().map(List::copyOf).toList();
    }

    public List<String> preferredMods() {
        return preferredMods;
    }

    public Set<String> blacklistMods() {
        return blacklistMods;
    }

    public List<List<String>> alternatives() {
        return alternatives;
    }

    public boolean isEligible(String tagId) {
        return isEligible(tagId, null);
    }

    /** Package-private observer seam (callers normally pass null). */
    boolean isEligible(String tagId, BiConsumer<String, Pattern> matchObserver) {
        if (!RegexSafety.isAcceptableTagId(tagId)) {
            return false;
        }
        // L-05/B-05: evaluate only the lists required by listMode, with whitelist-first short
        // circuit for USE_BOTH_LISTS. Ineligible tags never evaluate the other list.
        return switch (listMode) {
            case USE_WHITELIST -> matchesAny(whitelist, tagId, "whitelist", matchObserver);
            case USE_BLACKLIST -> !matchesAny(blacklist, tagId, "blacklist", matchObserver);
            case USE_BOTH_LISTS -> matchesAny(whitelist, tagId, "whitelist", matchObserver)
                    && !matchesAny(blacklist, tagId, "blacklist", matchObserver);
            case USE_NO_LIST -> true;
        };
    }

    private static boolean matchesAny(List<Pattern> patterns, String tagId, String listName,
                                      BiConsumer<String, Pattern> matchObserver) {
        for (Pattern pattern : patterns) {
            if (matchObserver != null) {
                matchObserver.accept(listName, pattern);
            }
            if (pattern.matcher(tagId).matches()) {
                return true;
            }
        }
        return false;
    }
}
