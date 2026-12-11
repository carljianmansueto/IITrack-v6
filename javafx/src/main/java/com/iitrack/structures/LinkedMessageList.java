package com.iitrack.structures;

import com.iitrack.model.Conversation.Message;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Singly linked list that holds a conversation's chat history.
 * New messages are appended at the tail in O(1); showing the chat walks the nodes head to tail in O(n).
 */
public class LinkedMessageList {
    private static final class Node {
        final Message value;
        Node next;
        Node(Message value) { this.value = value; }
    }

    private Node head;
    private Node tail;
    private int size;

    public LinkedMessageList(Collection<Message> messages) { messages.forEach(this::append); }

    public void append(Message message) {
        Node node = new Node(message);
        if (tail == null) head = tail = node;
        else { tail.next = node; tail = node; }
        size++;
    }

    public List<Message> toList() {
        List<Message> result = new ArrayList<>(size);
        for (Node node = head; node != null; node = node.next) result.add(node.value);
        return result;
    }

    public int size() { return size; }
}
