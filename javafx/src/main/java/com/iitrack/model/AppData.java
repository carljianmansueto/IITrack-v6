package com.iitrack.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AppData implements Serializable {
    private static final long serialVersionUID = 2L;

    private final List<User> users = new ArrayList<>();
    private final List<Item> items = new ArrayList<>();
    private final List<Conversation> conversations = new ArrayList<>();
    private final List<Notification> notifications = new ArrayList<>();
    /** Backing store of the undo Stack, oldest first. The last element is the top. */
    private final List<UndoAction> undoActions = new ArrayList<>();
    /** Per-user recently viewed item ids (a Stack), oldest first. */
    private final Map<String, List<String>> recentViews = new HashMap<>();
    private int nextRef = 1;
    /** Lets one-time cleanups of older saves run exactly once. */
    private int dataVersion;

    public List<User> getUsers() { return users; }
    public List<Item> getItems() { return items; }
    public List<Conversation> getConversations() { return conversations; }
    public List<Notification> getNotifications() { return notifications; }
    public List<UndoAction> getUndoActions() { return undoActions; }
    public Map<String, List<String>> getRecentViews() { return recentViews; }
    public int nextRefNumber() { return nextRef++; }
    public int getDataVersion() { return dataVersion; }
    public void setDataVersion(int value) { dataVersion = value; }
    public void setNextRef(int value) { nextRef = value; }
}
