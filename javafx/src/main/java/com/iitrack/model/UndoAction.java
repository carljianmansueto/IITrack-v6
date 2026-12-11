package com.iitrack.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** One entry on the undo Stack: enough information to put things back the way they were. */
public class UndoAction implements Serializable {
    private static final long serialVersionUID = 2L;

    public enum Type { DELETE, STATUS }

    private final Type type;
    private final String label;
    private final LocalDateTime date = LocalDateTime.now();
    private Item deletedItem;
    private int deletedIndex;
    private String itemId;
    private String previousStatus;
    private String previousReturnedTo;
    private List<Claim> previousClaims;
    private Claim previousApprovedClaim;

    private UndoAction(Type type, String label) {
        this.type = type;
        this.label = label;
    }

    public static UndoAction deletion(Item item, int index) {
        UndoAction action = new UndoAction(Type.DELETE, "Deleted “" + item.getName() + "”");
        action.deletedItem = item;
        action.deletedIndex = index;
        return action;
    }

    public static UndoAction statusChange(Item item, String label) {
        UndoAction action = new UndoAction(Type.STATUS, label);
        action.itemId = item.getId();
        action.previousStatus = item.getStatus();
        action.previousReturnedTo = item.getReturnedTo();
        action.previousClaims = new ArrayList<>(item.getClaims());
        action.previousApprovedClaim = item.getApprovedClaim();
        return action;
    }

    public Type getType() { return type; }
    public String getLabel() { return label; }
    public LocalDateTime getDate() { return date; }
    public Item getDeletedItem() { return deletedItem; }
    public int getDeletedIndex() { return deletedIndex; }
    public String getItemId() { return itemId; }
    public String getPreviousStatus() { return previousStatus; }
    public String getPreviousReturnedTo() { return previousReturnedTo; }
    public List<Claim> getPreviousClaims() { return previousClaims; }
    public Claim getPreviousApprovedClaim() { return previousApprovedClaim; }
}
