package com.iitrack.algorithms;

import com.iitrack.model.Item;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Searching and sorting for the report board. Every method returns a {@link Run} so the screen can show
 * which algorithm ran, how many steps it took, and how long it took.
 */
public final class ItemAlgorithms {
    private static final Pattern REPORT_ID = Pattern.compile("^#?iit-?(\\d{1,6})$", Pattern.CASE_INSENSITIVE);

    private ItemAlgorithms() {}

    public record Run(List<Item> items, String algorithm, String complexity, long steps, double millis) {
        public String describeSort() {
            return String.format(Locale.ROOT, "Sorted %d item%s in %.2f ms using %s (%s, %d step%s)", items.size(),
                    items.size() == 1 ? "" : "s", millis, algorithm, complexity, steps, steps == 1 ? "" : "s");
        }
    }

    /** Turns "#iit-12", "IIT0012" or "iit-0012" into "IIT-0012"; returns null when the text is not a report ID. */
    public static String normalizeRef(String text) {
        if (text == null) return null;
        Matcher matcher = REPORT_ID.matcher(text.trim());
        return matcher.matches() ? String.format("IIT-%04d", Integer.parseInt(matcher.group(1))) : null;
    }

    /** Linear / substring search: checks every item's name, description, location and category. O(n). */
    public static Run linearSearch(List<Item> items, String keyword) {
        long started = System.nanoTime();
        String query = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        List<Item> results = new ArrayList<>();
        long steps = 0;
        for (Item item : items) {
            steps++;
            if (query.isEmpty() || (item.getName() + " " + item.getDescription() + " " + item.place() + " "
                    + item.getCategory()).toLowerCase(Locale.ROOT).contains(query)) {
                results.add(item);
            }
        }
        return new Run(results, "Linear Search", "O(n)", steps, millisSince(started));
    }

    /** Binary search by report ID. The list MUST already be sorted by ref (see {@link #sortByRef}). O(log n). */
    public static Run binarySearchByRef(List<Item> sortedByRef, String ref) {
        long started = System.nanoTime();
        int low = 0, high = sortedByRef.size() - 1;
        long steps = 0;
        List<Item> found = new ArrayList<>();
        while (low <= high) {
            steps++;
            int middle = (low + high) >>> 1;
            int order = sortedByRef.get(middle).getRef().compareTo(ref);
            if (order == 0) { found.add(sortedByRef.get(middle)); break; }
            if (order < 0) low = middle + 1; else high = middle - 1;
        }
        return new Run(found, "Binary Search", "O(log n)", steps, millisSince(started));
    }

    public static Run sortByRef(List<Item> items) {
        return mergeSort(items, Comparator.comparing(Item::getRef));
    }

    public static Run bubbleSort(List<Item> input, Comparator<Item> comparator) {
        long started = System.nanoTime();
        long[] steps = {0};
        Comparator<Item> counting = counting(comparator, steps);
        List<Item> items = new ArrayList<>(input);
        for (int end = items.size() - 1; end > 0; end--) {
            boolean swapped = false;
            for (int index = 0; index < end; index++) {
                if (counting.compare(items.get(index), items.get(index + 1)) > 0) {
                    Collections.swap(items, index, index + 1);
                    swapped = true;
                }
            }
            if (!swapped) break;
        }
        return new Run(items, "Bubble Sort", "O(n²)", steps[0], millisSince(started));
    }

    public static Run mergeSort(List<Item> input, Comparator<Item> comparator) {
        long started = System.nanoTime();
        long[] steps = {0};
        List<Item> sorted = divide(input, counting(comparator, steps));
        return new Run(sorted, "Merge Sort", "O(n log n)", steps[0], millisSince(started));
    }

    private static List<Item> divide(List<Item> input, Comparator<Item> comparator) {
        if (input.size() < 2) return new ArrayList<>(input);
        int middle = input.size() / 2;
        List<Item> left = divide(input.subList(0, middle), comparator);
        List<Item> right = divide(input.subList(middle, input.size()), comparator);
        List<Item> merged = new ArrayList<>(input.size());
        int leftIndex = 0, rightIndex = 0;
        while (leftIndex < left.size() && rightIndex < right.size()) {
            if (comparator.compare(left.get(leftIndex), right.get(rightIndex)) <= 0) merged.add(left.get(leftIndex++));
            else merged.add(right.get(rightIndex++));
        }
        merged.addAll(left.subList(leftIndex, left.size()));
        merged.addAll(right.subList(rightIndex, right.size()));
        return merged;
    }

    /** Quick Sort: Lomuto partition with the middle element as pivot. Average O(n log n), worst case O(n²). */
    public static Run quickSort(List<Item> input, Comparator<Item> comparator) {
        long started = System.nanoTime();
        long[] steps = {0};
        List<Item> items = new ArrayList<>(input);
        quick(items, 0, items.size() - 1, counting(comparator, steps));
        return new Run(items, "Quick Sort", "O(n log n) avg", steps[0], millisSince(started));
    }

    private static void quick(List<Item> items, int low, int high, Comparator<Item> comparator) {
        while (low < high) {
            Collections.swap(items, (low + high) >>> 1, high);
            Item pivot = items.get(high);
            int boundary = low;
            for (int index = low; index < high; index++) {
                if (comparator.compare(items.get(index), pivot) < 0) Collections.swap(items, boundary++, index);
            }
            Collections.swap(items, boundary, high);
            // Recurse into the smaller half and loop on the larger one to keep the call stack shallow.
            if (boundary - low < high - boundary) { quick(items, low, boundary - 1, comparator); low = boundary + 1; }
            else { quick(items, boundary + 1, high, comparator); high = boundary - 1; }
        }
    }

    private static Comparator<Item> counting(Comparator<Item> comparator, long[] steps) {
        return (a, b) -> { steps[0]++; return comparator.compare(a, b); };
    }

    private static double millisSince(long startedNanos) { return (System.nanoTime() - startedNanos) / 1_000_000.0; }
}
