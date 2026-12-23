package com.kirinvx.mekanismsuperbworks.recipe;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * B-05 conservative external-regex guard for InstantUnify tag-eligibility patterns.
 * External patterns are limited to 256 characters and each list to 256 patterns. Catastrophic
 * backtracking constructs are rejected before Pattern.compile: nested quantifiers such as
 * (a+)+, (.*)*, (.+){n,}, (a{1,3})+, backreferences, lookarounds/other (?...) constructs (only
 * plain/non-capturing groups are allowed), and malformed/unterminated repetition syntax. Common
 * linear InstantUnify patterns (forge:plates/.*, character classes, alternation, lazy/possessive
 * linear quantifiers) remain accepted. Tag ids actually matched are bounded to 256 characters.
 * This is intentionally conservative rather than a complete backtracking analyzer.
 */
public final class RegexSafety {
    public static final int MAX_PATTERN_LENGTH = 256;
    public static final int MAX_TAG_ID_LENGTH = 256;
    public static final int MAX_PATTERNS_PER_LIST = 256;

    private RegexSafety() {
    }

    /** Returns null when the pattern is acceptable, otherwise a readable rejection reason. */
    public static String problem(String pattern) {
        if (pattern == null || pattern.isEmpty()) {
            return "regex is empty";
        }
        if (pattern.length() > MAX_PATTERN_LENGTH) {
            return "regex length " + pattern.length() + " exceeds " + MAX_PATTERN_LENGTH;
        }
        Deque<Boolean> groupHasQuantifier = new ArrayDeque<>();
        boolean lastAtomWasClosedGroup = false;
        boolean lastClosedGroupHadQuantifier = false;
        boolean justSawQuantifier = false;
        int length = pattern.length();
        int i = 0;
        while (i < length) {
            char c = pattern.charAt(i);
            if (c == '\\') {
                if (i + 1 >= length) {
                    return "dangling escape at end of regex";
                }
                char escaped = pattern.charAt(i + 1);
                if (escaped >= '1' && escaped <= '9') {
                    return "backreferences are not allowed";
                }
                if (escaped == 'k') {
                    return "named backreferences are not allowed";
                }
                i += 2;
                lastAtomWasClosedGroup = false;
                lastClosedGroupHadQuantifier = false;
                justSawQuantifier = false;
                continue;
            }
            if (c == '[') {
                int j = i + 1;
                if (j < length && pattern.charAt(j) == '^') {
                    j++;
                }
                if (j < length && pattern.charAt(j) == ']') {
                    j++;
                }
                boolean closed = false;
                while (j < length) {
                    char cc = pattern.charAt(j);
                    if (cc == '\\') {
                        j += 2;
                        continue;
                    }
                    if (cc == ']') {
                        closed = true;
                        j++;
                        break;
                    }
                    j++;
                }
                if (!closed) {
                    return "unterminated character class";
                }
                i = j;
                lastAtomWasClosedGroup = false;
                lastClosedGroupHadQuantifier = false;
                justSawQuantifier = false;
                continue;
            }
            if (c == '(') {
                if (i + 1 < length && pattern.charAt(i + 1) == '?') {
                    if (i + 2 < length && pattern.charAt(i + 2) == ':') {
                        groupHasQuantifier.push(false);
                        i += 3;
                        lastAtomWasClosedGroup = false;
                        lastClosedGroupHadQuantifier = false;
                        justSawQuantifier = false;
                        continue;
                    }
                    return "lookarounds/flags/other (?...) groups are not allowed";
                }
                groupHasQuantifier.push(false);
                i++;
                lastAtomWasClosedGroup = false;
                lastClosedGroupHadQuantifier = false;
                justSawQuantifier = false;
                continue;
            }
            if (c == ')') {
                if (groupHasQuantifier.isEmpty()) {
                    return "unmatched closing parenthesis";
                }
                boolean hadQuantifier = groupHasQuantifier.pop();
                if (hadQuantifier && !groupHasQuantifier.isEmpty()) {
                    groupHasQuantifier.pop();
                    groupHasQuantifier.push(true);
                }
                lastAtomWasClosedGroup = true;
                lastClosedGroupHadQuantifier = hadQuantifier;
                justSawQuantifier = false;
                i++;
                continue;
            }
            if (c == '*' || c == '+' || c == '?' || c == '{') {
                if (justSawQuantifier) {
                    return "consecutive quantifiers are not allowed";
                }
                int quantifierEnd = i + 1;
                if (c == '{') {
                    int close = pattern.indexOf('}', i + 1);
                    if (close < 0) {
                        return "unterminated repetition quantifier";
                    }
                    String body = pattern.substring(i + 1, close);
                    if (!body.matches("\\d+(?:,\\d*)?|,\\d+")) {
                        return "unsupported or invalid repetition quantifier '{" + body + "}'";
                    }
                    quantifierEnd = close + 1;
                }
                if (lastAtomWasClosedGroup && lastClosedGroupHadQuantifier) {
                    return "nested quantifier/backtracking construct is not allowed";
                }
                if (!groupHasQuantifier.isEmpty()) {
                    groupHasQuantifier.pop();
                    groupHasQuantifier.push(true);
                }
                i = quantifierEnd;
                if (i < length && (pattern.charAt(i) == '?' || pattern.charAt(i) == '+')) {
                    // Lazy/possessive modifier of this same linear quantifier; not a new quantifier.
                    i++;
                }
                lastAtomWasClosedGroup = false;
                lastClosedGroupHadQuantifier = false;
                justSawQuantifier = true;
                continue;
            }
            lastAtomWasClosedGroup = false;
            lastClosedGroupHadQuantifier = false;
            justSawQuantifier = false;
            i++;
        }
        if (!groupHasQuantifier.isEmpty()) {
            return "unclosed group";
        }
        return null;
    }

    public static boolean isAcceptableTagId(String tagId) {
        return tagId != null && !tagId.isEmpty() && tagId.length() <= MAX_TAG_ID_LENGTH;
    }
}
