package com.iitrack.service;

import com.iitrack.model.Item;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/**
 * Smart auto-matching between Lost and Found reports.
 * Score = 2 (same category) + 2 (same location) + up to 3 (shared keywords, simple word overlap).
 * A pair is a possible match when score >= 4 and it shares the category or at least two keywords.
 */
public final class Matcher {
    public static final int MAX_SCORE = 7;
    private static final Set<String> STOP_WORDS = Set.of("the", "and", "with", "for", "has", "have", "are", "was", "from",
            "that", "this", "near", "inside", "left", "found", "lost", "its", "some", "one", "two", "three", "after",
            "before", "into", "onto", "but", "not", "you", "your", "mine", "there", "their", "very", "just", "like",
            "small", "big", "item", "items", "campus", "room", "building");

    private Matcher() {}

    public record Match(Item item, int score, int percent, List<String> sharedKeywords) {}

    public static Set<String> keywords(Item item) {
        Set<String> words = new TreeSet<>();
        String text = ((item.getName() == null ? "" : item.getName()) + " "
                + (item.getDescription() == null ? "" : item.getDescription())).toLowerCase(Locale.ROOT);
        for (String word : text.split("[^a-z0-9]+")) {
            if (word.length() > 3 && word.endsWith("s")) word = word.substring(0, word.length() - 1);
            if (word.length() >= 3 && !STOP_WORDS.contains(word)) words.add(word);
        }
        return words;
    }

    /** Opposite type, a different student, and still open. Best matches first. */
    public static List<Match> findMatches(Item item, List<Item> all) {
        List<Match> matches = new ArrayList<>();
        if (item == null || !item.isOpen()) return matches;
        Set<String> mine = keywords(item);
        for (Item other : all) {
            if (other.getId().equals(item.getId()) || other.getType().equals(item.getType())
                    || other.getOwnerId().equals(item.getOwnerId()) || !other.isOpen()) continue;
            List<String> shared = new ArrayList<>(mine);
            shared.retainAll(keywords(other));
            boolean sameCategory = item.getCategory().equals(other.getCategory());
            boolean sameLocation = item.placeKey().equals(other.placeKey());
            int score = (sameCategory ? 2 : 0) + (sameLocation ? 2 : 0) + Math.min(3, shared.size());
            if (score >= 4 && (sameCategory || shared.size() >= 2)) {
                matches.add(new Match(other, score, Math.round(score * 100f / MAX_SCORE), shared));
            }
        }
        matches.sort(Comparator.comparingInt(Match::score).reversed());
        return matches;
    }
}
