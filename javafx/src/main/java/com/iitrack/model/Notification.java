package com.iitrack.model;

import java.io.Serializable;
import java.time.LocalDateTime;

public class Notification implements Serializable {
    private static final long serialVersionUID = 2L;

    /** Where tapping the notification should go. */
    public enum View { ITEM, VERIFY, CHAT }

    private final String id;
    private final String userId;
    private String text;
    private final View view;
    private final String targetId;
    private LocalDateTime date;
    private boolean read;

    public Notification(String id, String userId, String text, View view, String targetId, LocalDateTime date) {
        this.id = id;
        this.userId = userId;
        this.text = text;
        this.view = view;
        this.targetId = targetId;
        this.date = date;
    }

    public String getId() { return id; }
    public String getUserId() { return userId; }
    public String getText() { return text; }
    public void setText(String text) { this.text = text; }
    public View getView() { return view; }
    public String getTargetId() { return targetId; }
    public LocalDateTime getDate() { return date; }
    public void setDate(LocalDateTime date) { this.date = date; }
    public boolean isRead() { return read; }
    public void setRead(boolean read) { this.read = read; }
}
