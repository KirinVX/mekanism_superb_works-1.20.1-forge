package com.kirinvx.mekanismsuperbworks.config;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;

/**
 * Shared B-03 guard for all TOML inputs (this mod's config and external InstantUnify config).
 * Before invoking the recursive NightConfig parser it enforces a maximum UTF-8 byte size and an
 * iterative lexical nesting-depth limit. Parser failures are converted to a checked
 * {@link GuardException}: RuntimeException, StackOverflowError and LinkageError are safely
 * reported to the caller's fallback path; ThreadDeath, OutOfMemoryError and other
 * VirtualMachineErrors are never swallowed. Our own Config inspection is shallow (only known
 * top-level sections/keys), so no deep recursive traversal is performed by this mod.
 */
public final class SafeTomlParser {
    /** 256 KiB maximum UTF-8 input (or on-disk file size). */
    public static final int MAX_BYTES = 256 * 1024;
    /** Maximum array/inline-table bracket nesting and dotted-key nesting depth. */
    public static final int MAX_NESTING_DEPTH = 64;

    private SafeTomlParser() {
    }

    @FunctionalInterface
    public interface RawParser {
        CommentedConfig parse(String text);
    }

    /** Parser seam: production callers use the default NightConfig TomlParser. */
    public static CommentedConfig parse(String text) throws GuardException {
        return parse(text, input -> new TomlParser().parse(new StringReader(input)));
    }

    public static CommentedConfig parse(String text, RawParser parser) throws GuardException {
        if (text == null) {
            throw new GuardException("TOML input is null");
        }
        if (exceedsMaxBytes(text)) {
            throw new GuardException("config exceeds maximum size " + MAX_BYTES + " bytes (got "
                    + byteLength(text) + " bytes); ignoring file");
        }
        String nesting = nestingProblem(text, MAX_NESTING_DEPTH);
        if (nesting != null) {
            throw new GuardException("TOML syntax error: " + nesting);
        }
        try {
            return parser.parse(text);
        } catch (StackOverflowError error) {
            throw new GuardException("TOML parse failed with StackOverflowError: " + safeMessage(error), error);
        } catch (LinkageError error) {
            throw new GuardException("TOML parse failed with " + error.getClass().getSimpleName() + ": "
                    + safeMessage(error), error);
        } catch (RuntimeException exception) {
            throw new GuardException("TOML syntax error: " + safeMessage(exception), exception);
        }
    }

    public static boolean exceedsMaxBytes(String text) {
        if (text == null) {
            return false;
        }
        // UTF-8 uses at least one byte per UTF-16 code unit, so this avoids allocating for huge text.
        if (text.length() > MAX_BYTES) {
            return true;
        }
        return byteLength(text) > MAX_BYTES;
    }

    private static int byteLength(String text) {
        return text.getBytes(StandardCharsets.UTF_8).length;
    }

    /**
     * Fully iterative scanner for TOML strings/comments plus []/{}/inline-table depth and dotted
     * key depth. Runs in O(n), never recurses, and rejects over-deep input before NightConfig's
     * recursive parser is called. Conservative: only syntactically significant nesting outside
     * strings/comments is counted; dotted key segments before '=' on a single line are bounded too.
     */
    static String nestingProblem(String text, int maxDepth) {
        final int normal = 0;
        final int basic = 1;
        final int literal = 2;
        final int multilineBasic = 3;
        final int multilineLiteral = 4;
        final int comment = 5;
        int state = normal;
        int depth = 0;
        int length = text.length();
        for (int i = 0; i < length; i++) {
            char c = text.charAt(i);
            switch (state) {
                case comment -> {
                    if (c == '\n' || c == '\r') {
                        state = normal;
                    }
                }
                case basic -> {
                    if (c == '\\') {
                        i++;
                    } else if (c == '"' || c == '\n' || c == '\r') {
                        state = normal;
                    }
                }
                case literal -> {
                    if (c == '\'' || c == '\n' || c == '\r') {
                        state = normal;
                    }
                }
                case multilineBasic -> {
                    if (c == '\\') {
                        i++;
                    } else if (c == '"' && i + 2 < length
                            && text.charAt(i + 1) == '"' && text.charAt(i + 2) == '"') {
                        i += 2;
                        state = normal;
                    }
                }
                case multilineLiteral -> {
                    if (c == '\'' && i + 2 < length
                            && text.charAt(i + 1) == '\'' && text.charAt(i + 2) == '\'') {
                        i += 2;
                        state = normal;
                    }
                }
                default -> {
                    if (c == '#') {
                        state = comment;
                    } else if (c == '"') {
                        if (i + 2 < length && text.charAt(i + 1) == '"' && text.charAt(i + 2) == '"') {
                            i += 2;
                            state = multilineBasic;
                        } else {
                            state = basic;
                        }
                    } else if (c == '\'') {
                        if (i + 2 < length && text.charAt(i + 1) == '\'' && text.charAt(i + 2) == '\'') {
                            i += 2;
                            state = multilineLiteral;
                        } else {
                            state = literal;
                        }
                    } else if (c == '[' || c == '{') {
                        depth++;
                        if (depth > maxDepth) {
                            return "nesting depth exceeds " + maxDepth + " (detected at char " + i + ")";
                        }
                    } else if (c == ']' || c == '}') {
                        if (depth > 0) {
                            depth--;
                        }
                    }
                }
            }
        }
        // Dotted keys outside brackets can also create deeply nested Config objects in NightConfig.
        for (String line : text.split("\\R", -1)) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("[")) {
                continue;
            }
            int equals = trimmed.indexOf('=');
            if (equals <= 0) {
                continue;
            }
            String keyPart = trimmed.substring(0, equals);
            int dots = 0;
            for (int i = 0; i < keyPart.length(); i++) {
                if (keyPart.charAt(i) == '.') {
                    dots++;
                }
            }
            if (dots > maxDepth) {
                return "dotted key depth exceeds " + maxDepth;
            }
        }
        return null;
    }

    private static String safeMessage(Throwable throwable) {
        String message = throwable.getMessage();
        if (message == null || message.isBlank()) {
            return throwable.getClass().getSimpleName();
        }
        return message.replace('\n', ' ').replace('\r', ' ');
    }

    public static final class GuardException extends Exception {
        private static final long serialVersionUID = 1L;

        public GuardException(String message) {
            super(message);
        }

        public GuardException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
