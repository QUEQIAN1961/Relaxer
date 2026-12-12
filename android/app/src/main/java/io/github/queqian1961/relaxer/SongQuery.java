package io.github.queqian1961.relaxer;

import java.text.Normalizer;
import java.util.Locale;

/** Some public search responses contain suggestions unrelated to the submitted text. */
final class SongQuery {
    private final String[] terms;
    SongQuery(String text) {
        terms = normalize(text).trim().split("\\s+");
    }
    private static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
    }
    boolean matches(String... fields) {
        String haystack = normalize(String.join(" ",fields)).replaceAll("\\s+","");
        for(String term:terms) if(!haystack.contains(term)) return false;
        return true;
    }
}
