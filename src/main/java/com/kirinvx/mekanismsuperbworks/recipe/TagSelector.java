package com.kirinvx.mekanismsuperbworks.recipe;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * Deterministic D03 tag-to-item representative selection. This is this project's independent
 * interpretation of the optional InstantUnify configuration, not a call to its replace methods.
 */
public final class TagSelector {
    private TagSelector() {
    }

    public record Selection(String itemId) {
    }

    /**
     * @param config         valid external snapshot, or null for plain default selection
     * @param tagId          full tag id such as forge:plates/steel
     * @param directMemberIds current resolved direct members, as item registry ids
     * @param membersByTag   lookup of current resolved direct tag members
     * @return selected representative item id, or null when the tag has no usable direct member
     */
    public static Selection select(UnifyConfig config, String tagId,
                                   List<String> directMemberIds, Function<String, List<String>> membersByTag) {
        if (!RegexSafety.isAcceptableTagId(tagId) || directMemberIds == null || directMemberIds.isEmpty()) {
            return null;
        }
        List<String> direct = sortedUnique(directMemberIds);
        if (direct.isEmpty()) {
            return null;
        }
        if (config == null) {
            return new Selection(direct.get(0));
        }
        if (!config.isEligible(tagId)) {
            return new Selection(direct.get(0));
        }

        int colon = tagId.indexOf(':');
        if (colon <= 0 || colon == tagId.length() - 1) {
            return new Selection(direct.get(0));
        }
        String namespace = tagId.substring(0, colon);
        String path = tagId.substring(colon + 1);
        Set<String> equivalentTags = new LinkedHashSet<>();
        equivalentTags.add(tagId);
        for (List<String> group : config.alternatives()) {
            for (String word : group) {
                if (!path.contains(word)) {
                    continue;
                }
                for (String replacement : group) {
                    if (!replacement.equals(word)) {
                        String equivalent = namespace + ":" + path.replace(word, replacement);
                        if (RegexSafety.isAcceptableTagId(equivalent)) {
                            equivalentTags.add(equivalent);
                        }
                    }
                }
            }
        }

        Set<String> candidates = new LinkedHashSet<>();
        if (membersByTag != null) {
            for (String equivalentTag : equivalentTags) {
                List<String> members = membersByTag.apply(equivalentTag);
                if (members == null) {
                    continue;
                }
                for (String candidate : members) {
                    if (candidate == null || candidate.isEmpty()) {
                        continue;
                    }
                    int candidateColon = candidate.indexOf(':');
                    if (candidateColon <= 0) {
                        continue;
                    }
                    String candidateNamespace = candidate.substring(0, candidateColon);
                    if (!config.blacklistMods().contains(candidateNamespace)) {
                        candidates.add(candidate);
                    }
                }
            }
        }
        int candidateCount = candidates.size();
        if (candidateCount == 0) {
            return new Selection(direct.get(0));
        }

        List<String> preferredOrder = config.preferredMods();
        List<String> ranked = new ArrayList<>(candidates);
        ranked.sort(Comparator
                .comparingInt((String id) -> rankOf(preferredOrder, namespaceOf(id)))
                .thenComparing(Comparator.naturalOrder()));
        return new Selection(ranked.get(0));
    }

    private static int rankOf(List<String> preferredMods, String namespace) {
        int index = preferredMods.indexOf(namespace);
        return index < 0 ? Integer.MAX_VALUE : index;
    }

    private static String namespaceOf(String id) {
        int colon = id.indexOf(':');
        return colon < 0 ? "" : id.substring(0, colon);
    }

    private static List<String> sortedUnique(List<String> values) {
        return new ArrayList<>(new java.util.TreeSet<>(values));
    }
}
