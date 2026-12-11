package com.iitrack.structures;

import com.iitrack.model.Item;

import java.util.ArrayList;
import java.util.List;

public class LinkedItemList {
    private static class Node {
        Item value;
        Node next;
        Node(Item value) { this.value = value; }
    }

    private Node head;
    private Node tail;
    private int size;

    public LinkedItemList(List<Item> items) {
        items.forEach(this::insertAtTail);
    }

    public void insertAtHead(Item item) {
        Node node = new Node(item);
        node.next = head;
        head = node;
        if (tail == null) tail = node;
        size++;
    }

    public void insertAtTail(Item item) {
        Node node = new Node(item);
        if (tail == null) head = tail = node;
        else {
            tail.next = node;
            tail = node;
        }
        size++;
    }

    public Item findById(String id) {
        for (Node node = head; node != null; node = node.next) {
            if (node.value.getId().equals(id)) return node.value;
        }
        return null;
    }

    public Item deleteById(String id) {
        Node previous = null;
        for (Node node = head; node != null; node = node.next) {
            if (node.value.getId().equals(id)) {
                if (previous == null) head = node.next;
                else previous.next = node.next;
                if (node == tail) tail = previous;
                size--;
                return node.value;
            }
            previous = node;
        }
        return null;
    }

    public List<Item> toList() {
        List<Item> result = new ArrayList<>();
        for (Node node = head; node != null; node = node.next) result.add(node.value);
        return result;
    }

    public int size() { return size; }
}
