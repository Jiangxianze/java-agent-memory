package io.github.javaagentmemory.core.util;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TextSignals {
    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}_-]+");
    private static final Pattern MARKED_ENTITY = Pattern.compile("[#@]([\\p{L}\\p{N}_-]{2,})");
    private static final Pattern CAPITALIZED = Pattern.compile("\\b[A-Z][A-Za-z0-9_-]{2,}\\b");
    private static final Set<String> STOP_WORDS = Set.of(
            "the", "and", "for", "that", "this", "with", "from", "have", "has", "was", "were",
            "you", "your", "user", "assistant", "what", "when", "where", "which", "how", "why",
            "一个", "这个", "那个", "我们", "你们", "他们", "什么", "怎么", "可以", "就是", "以及",
            "但是", "因为", "所以", "我的", "你的", "他的", "她的", "它的");

    private TextSignals() {
    }

    public static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ")
                .trim();
    }

    public static Set<String> tokens(String text) {
        LinkedHashSet<String> result = new LinkedHashSet<>();
        Matcher matcher = WORD.matcher(normalize(text));
        while (matcher.find()) {
            String token = matcher.group();
            if (token.length() > 1 && !STOP_WORDS.contains(token)) {
                result.add(token);
            }
            addCjkBigrams(token, result);
        }
        return Set.copyOf(result);
    }

    public static Set<String> entities(String text) {
        LinkedHashSet<String> entities = new LinkedHashSet<>();
        Matcher markedMatcher = MARKED_ENTITY.matcher(text);
        while (markedMatcher.find() && entities.size() < 12) {
            entities.add(normalize(markedMatcher.group(1)));
        }
        Matcher capitalizedMatcher = CAPITALIZED.matcher(text);
        while (capitalizedMatcher.find() && entities.size() < 12) {
            entities.add(normalize(capitalizedMatcher.group()));
        }
        if (entities.isEmpty()) {
            Map<String, Integer> frequencies = new HashMap<>();
            tokens(text).forEach(token -> frequencies.merge(token, 1, Integer::sum));
            frequencies.entrySet().stream()
                    .sorted(Map.Entry.<String, Integer>comparingByValue().reversed()
                            .thenComparing(Map.Entry.comparingByKey()))
                    .limit(8)
                    .map(Map.Entry::getKey)
                    .forEach(entities::add);
        }
        return Set.copyOf(entities);
    }

    public static double jaccard(Set<String> left, Set<String> right) {
        if (left.isEmpty() || right.isEmpty()) {
            return 0;
        }
        Set<String> intersection = new HashSet<>(left);
        intersection.retainAll(right);
        Set<String> union = new HashSet<>(left);
        union.addAll(right);
        return (double) intersection.size() / union.size();
    }

    public static Set<String> intersection(Set<String> left, Set<String> right) {
        Set<String> result = new HashSet<>(left);
        result.retainAll(right);
        return Set.copyOf(result);
    }

    private static void addCjkBigrams(String token, Set<String> target) {
        List<Integer> cjk = new ArrayList<>();
        token.codePoints()
                .filter(TextSignals::isCjk)
                .forEach(cjk::add);
        if (cjk.size() < 2) {
            return;
        }
        for (int index = 0; index < cjk.size() - 1; index++) {
            target.add(new String(new int[]{cjk.get(index), cjk.get(index + 1)}, 0, 2));
        }
    }

    private static boolean isCjk(int codePoint) {
        Character.UnicodeScript script = Character.UnicodeScript.of(codePoint);
        return script == Character.UnicodeScript.HAN
                || script == Character.UnicodeScript.HIRAGANA
                || script == Character.UnicodeScript.KATAKANA
                || script == Character.UnicodeScript.HANGUL;
    }
}
