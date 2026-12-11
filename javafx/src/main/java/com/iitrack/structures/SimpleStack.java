package com.iitrack.structures;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.List;

/** Stack: Last In, First Out. The most recent push is the first pop. */
public class SimpleStack<T> {
    private final Deque<T> values = new ArrayDeque<>();

    /** The last element of {@code initial} ends up on top, so a list kept oldest-first round-trips correctly. */
    public SimpleStack(Collection<T> initial) { initial.forEach(values::push); }
    public void push(T value) { values.push(value); }
    public T pop() { return values.poll(); }
    public T peek() { return values.peek(); }
    public boolean isEmpty() { return values.isEmpty(); }
    public int size() { return values.size(); }
    /** Top of the stack first (newest first). */
    public List<T> toListNewestFirst() { return new ArrayList<>(values); }
    /** Bottom of the stack first (oldest first), the order used for saving. */
    public List<T> toListOldestFirst() {
        List<T> result = toListNewestFirst();
        java.util.Collections.reverse(result);
        return result;
    }
}
