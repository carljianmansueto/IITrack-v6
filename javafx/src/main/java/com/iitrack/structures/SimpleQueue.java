package com.iitrack.structures;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.List;

/** Queue: First In, First Out. Used for each item's claim line. */
public class SimpleQueue<T> {
    private final Deque<T> values;
    public SimpleQueue(Collection<T> values) { this.values = new ArrayDeque<>(values); }
    public void enqueue(T value) { values.addLast(value); }
    public T dequeue() { return values.pollFirst(); }
    public T peek() { return values.peekFirst(); }
    public boolean isEmpty() { return values.isEmpty(); }
    public int size() { return values.size(); }
    public List<T> toList() { return new ArrayList<>(values); }
}
