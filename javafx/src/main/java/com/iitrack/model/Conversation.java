package com.iitrack.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Conversation implements Serializable {
    private static final long serialVersionUID = 2L;

    public record Message(String id, String senderId, String text, LocalDateTime date) implements Serializable {}

    private final String id;
    private final String itemId;
    private final List<String> memberIds;
    private final List<Message> messages = new ArrayList<>();

    public Conversation(String id, String itemId, List<String> memberIds) {
        this.id = id;
        this.itemId = itemId;
        this.memberIds = new ArrayList<>(memberIds);
    }

    public String getId() { return id; }
    public String getItemId() { return itemId; }
    public List<String> getMemberIds() { return memberIds; }
    public List<Message> getMessages() { return messages; }
}
