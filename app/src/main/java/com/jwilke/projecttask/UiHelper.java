/*
 * File: app/src/main/java/com/jwilke/projecttask/UiHelper.java
 * Date: 2026-11-30 02:48 EST
 * Author: Jeffrey A. Wilke
 * Package: com.jwilke.projecttask
 * Description: Programmatic UI styling helpers, Android 15+ edge-to-edge window insets, and task description grammar/sentence formatter.
 */
package com.jwilke.projecttask;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.View;
import android.view.WindowInsets;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class UiHelper {

    private static final int[] DYNAMIC_STAGE_PALETTE = new int[]{
            Color.parseColor("#2563EB"), // Royal Blue
            Color.parseColor("#7C3AED"), // Violet
            Color.parseColor("#0D9488"), // Teal
            Color.parseColor("#DB2777"), // Magenta
            Color.parseColor("#4F46E5"), // Indigo
            Color.parseColor("#0891B2")  // Cyan
    };

    private static final Pattern DUPLICATE_WORD_PATTERN =
            Pattern.compile("\\b([A-Za-z]+)\\s+\\1\\b", Pattern.CASE_INSENSITIVE);

    private static final Pattern ARTICLE_A_PATTERN =
            Pattern.compile("\\b([Aa])\\s+([aeiouAEIOU][A-Za-z]*)\\b");

    private static final Pattern MISSING_SPACE_AFTER_SENTENCE_PATTERN =
            Pattern.compile("([a-z]{3,}[.!?])([a-z]{2,})\\b");

    private static final String[][] CONTRACTION_MAP = new String[][]{
            {"im", "I'm"},
            {"ive", "I've"},
            {"dont", "don't"},
            {"doesnt", "doesn't"},
            {"didnt", "didn't"},
            {"cant", "can't"},
            {"wont", "won't"},
            {"wouldnt", "wouldn't"},
            {"couldnt", "couldn't"},
            {"shouldnt", "shouldn't"},
            {"isnt", "isn't"},
            {"arent", "aren't"},
            {"wasnt", "wasn't"},
            {"werent", "weren't"},
            {"hasnt", "hasn't"},
            {"havent", "haven't"},
            {"hadnt", "hadn't"},
            {"thats", "that's"},
            {"whats", "what's"},
            {"theres", "there's"},
            {"theyre", "they're"},
            {"youre", "you're"},
            {"weve", "we've"},
            {"theyve", "they've"},
            {"youve", "you've"}
    };

    private UiHelper() {
    }

    public static int dp(Context context, int dpValue) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                dpValue,
                context.getResources().getDisplayMetrics()
        ));
    }

    public static void applySystemBarInsets(final View rootView, final int basePaddingDp) {
        if (rootView == null) {
            return;
        }
        final int basePx = dp(rootView.getContext(), basePaddingDp);
        rootView.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int left = basePx;
                int top = basePx;
                int right = basePx;
                int bottom = basePx;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Insets sysBars = insets.getInsets(WindowInsets.Type.systemBars());
                    left += sysBars.left;
                    top += sysBars.top;
                    right += sysBars.right;
                    bottom += sysBars.bottom;
                } else {
                    left += insets.getSystemWindowInsetLeft();
                    top += insets.getSystemWindowInsetTop();
                    right += insets.getSystemWindowInsetRight();
                    bottom += insets.getSystemWindowInsetBottom();
                }
                v.setPadding(left, top, right, bottom);
                return insets;
            }
        });
    }

    public static GradientDrawable roundedBox(int fillColor, int strokeColor, int strokeWidthPx, float radiusPx) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(fillColor);
        if (strokeWidthPx > 0) {
            drawable.setStroke(strokeWidthPx, strokeColor);
        }
        drawable.setCornerRadius(radiusPx);
        return drawable;
    }

    public static int getStageBadgeColor(String stageName, boolean isClosed) {
        if (isClosed) {
            return Color.parseColor("#059669"); // Emerald Green for closed/done
        }
        if (stageName == null) {
            return Color.parseColor("#475569");
        }
        String lower = stageName.toLowerCase(Locale.US);
        if (lower.contains("bug") || lower.contains("fix") || lower.contains("error") || lower.contains("urgent")) {
            return Color.parseColor("#DC2626"); // Crimson Red
        }
        if (lower.contains("idea") || lower.contains("feature") || lower.contains("backlog") || lower.contains("plan")) {
            return Color.parseColor("#7C3AED"); // Violet
        }
        if (lower.contains("progress") || lower.contains("dev") || lower.contains("build") || lower.contains("wip")) {
            return Color.parseColor("#D97706"); // Amber Orange
        }
        if (lower.contains("test") || lower.contains("qa") || lower.contains("review")) {
            return Color.parseColor("#0284C7"); // Ocean Blue
        }
        int hash = Math.abs(lower.hashCode());
        return DYNAMIC_STAGE_PALETTE[hash % DYNAMIC_STAGE_PALETTE.length];
    }

    /**
     * Normalizes task descriptions so every sentence starts with a capital letter,
     * ends with terminal punctuation, and applies common English grammar cleanups
     * while preserving technical code identifiers and file extensions.
     */
    public static String formatTaskDescription(String rawText) {
        if (rawText == null) {
            return "";
        }
        String normalized = rawText.replace("\r\n", "\n").replace('\r', '\n').trim();
        if (normalized.isEmpty()) {
            return "";
        }

        // 1. Clean horizontal whitespace per line while preserving intentional line breaks
        String[] rawLines = normalized.split("\n");
        StringBuilder lineBuilder = new StringBuilder();
        for (int i = 0; i < rawLines.length; i++) {
            String cleanLine = rawLines[i].trim().replaceAll("[ \\t]+", " ");
            if (i > 0) {
                lineBuilder.append('\n');
            }
            lineBuilder.append(cleanLine);
        }
        String text = lineBuilder.toString().replaceAll("\\n{3,}", "\n\n").trim();

        // 2. Fix spacing around punctuation
        text = text.replaceAll("\\s+([,.!?;:])", "$1");
        text = text.replaceAll("([,;])([A-Za-z])", "$1 $2");
        text = insertMissingSentenceSpaces(text);

        // 3. Collapse accidental duplicate words (e.g., "the the" -> "the")
        Matcher dupMatcher = DUPLICATE_WORD_PATTERN.matcher(text);
        while (dupMatcher.find()) {
            text = dupMatcher.replaceFirst("$1");
            dupMatcher = DUPLICATE_WORD_PATTERN.matcher(text);
        }

        // 4. Capitalize standalone pronoun "i" -> "I"
        text = text.replaceAll("(?<![A-Za-z0-9_])i(?![A-Za-z0-9_])", "I");

        // 5. Restore apostrophes in common contractions
        text = fixCommonContractions(text);

        // 6. Fix indefinite article "a" -> "an" before vowel sounds
        text = fixIndefiniteArticles(text);

        // 7. Capitalize the first letter of every sentence and new line
        text = capitalizeSentences(text);

        // 8. Enforce terminal punctuation
        text = text.replaceAll("[,;:]+$", "").trim();
        if (!text.isEmpty() && !endsWithTerminalPunctuation(text)) {
            text += ".";
        }

        return text;
    }

    private static String insertMissingSentenceSpaces(String text) {
        Matcher m = MISSING_SPACE_AFTER_SENTENCE_PATTERN.matcher(text);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String left = m.group(1);
            String right = m.group(2);
            if (left.endsWith(".") && isKnownFileExtension(right)) {
                m.appendReplacement(sb, Matcher.quoteReplacement(left + right));
            } else {
                m.appendReplacement(sb, Matcher.quoteReplacement(left + " " + right));
            }
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static boolean isKnownFileExtension(String ext) {
        String lower = ext.toLowerCase(Locale.US);
        return lower.equals("java") || lower.equals("kt") || lower.equals("xml")
                || lower.equals("json") || lower.equals("csv") || lower.equals("db")
                || lower.equals("sql") || lower.equals("txt") || lower.equals("md")
                || lower.equals("html") || lower.equals("css") || lower.equals("js")
                || lower.equals("ts") || lower.equals("py") || lower.equals("dart")
                || lower.equals("gradle") || lower.equals("apk") || lower.equals("png")
                || lower.equals("jpg") || lower.equals("jpeg") || lower.equals("svg")
                || lower.equals("pdf") || lower.equals("zip");
    }

    private static String fixCommonContractions(String text) {
        String result = text;
        for (String[] pair : CONTRACTION_MAP) {
            Pattern p = Pattern.compile("\\b" + pair[0] + "\\b", Pattern.CASE_INSENSITIVE);
            Matcher m = p.matcher(result);
            StringBuffer sb = new StringBuffer();
            while (m.find()) {
                String matched = m.group();
                String replacement = pair[1];
                if (Character.isUpperCase(matched.charAt(0))) {
                    replacement = Character.toUpperCase(replacement.charAt(0)) + replacement.substring(1);
                }
                m.appendReplacement(sb, Matcher.quoteReplacement(replacement));
            }
            m.appendTail(sb);
            result = sb.toString();
        }
        return result;
    }

    private static String fixIndefiniteArticles(String text) {
        Matcher m = ARTICLE_A_PATTERN.matcher(text);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String article = m.group(1);
            String nextWord = m.group(2);
            if (needsAnArticle(nextWord)) {
                String replacementArticle = Character.isUpperCase(article.charAt(0)) ? "An" : "an";
                m.appendReplacement(sb, Matcher.quoteReplacement(replacementArticle + " " + nextWord));
            } else {
                m.appendReplacement(sb, Matcher.quoteReplacement(article + " " + nextWord));
            }
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static boolean needsAnArticle(String word) {
        String lower = word.toLowerCase(Locale.US);
        if (lower.startsWith("one") || lower.startsWith("once") || lower.startsWith("eu")) {
            return false;
        }
        if (lower.startsWith("u")) {
            return !(lower.startsWith("use") || lower.startsWith("user")
                    || lower.startsWith("usual") || lower.startsWith("util")
                    || lower.startsWith("uniq") || lower.startsWith("unit")
                    || lower.startsWith("univ") || lower.startsWith("url")
                    || lower.startsWith("uri"));
        }
        char first = lower.charAt(0);
        return first == 'a' || first == 'e' || first == 'i' || first == 'o';
    }

    private static String capitalizeSentences(String text) {
        StringBuilder out = new StringBuilder(text.length());
        boolean capitalizeNext = true;

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.isLetter(c)) {
                if (capitalizeNext) {
                    out.append(Character.toUpperCase(c));
                    capitalizeNext = false;
                } else {
                    out.append(c);
                }
            } else {
                out.append(c);
                if (c == '\n') {
                    capitalizeNext = true;
                } else if (c == '.' || c == '!' || c == '?') {
                    boolean atEndOrSpace = (i + 1 >= text.length())
                            || Character.isWhitespace(text.charAt(i + 1))
                            || text.charAt(i + 1) == '"'
                            || text.charAt(i + 1) == '\'';
                    if (atEndOrSpace && !isAbbreviationAt(text, i)) {
                        capitalizeNext = true;
                    }
                }
            }
        }
        return out.toString();
    }

    private static boolean isAbbreviationAt(String text, int periodIndex) {
        if (text.charAt(periodIndex) != '.') {
            return false;
        }
        String prefix = text.substring(0, periodIndex + 1).toLowerCase(Locale.US);
        return prefix.endsWith("e.g.") || prefix.endsWith("i.e.")
                || prefix.endsWith("vs.") || prefix.endsWith("etc.")
                || prefix.endsWith("mr.") || prefix.endsWith("mrs.")
                || prefix.endsWith("dr.");
    }

    private static boolean endsWithTerminalPunctuation(String text) {
        int idx = text.length() - 1;
        while (idx >= 0 && (text.charAt(idx) == '"' || text.charAt(idx) == '\'' || text.charAt(idx) == ')')) {
            idx--;
        }
        if (idx < 0) {
            return false;
        }
        char last = text.charAt(idx);
        return last == '.' || last == '!' || last == '?';
    }
}
