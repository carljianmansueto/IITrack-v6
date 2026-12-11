package com.iitrack.service;

import com.iitrack.data.DataStore;
import com.iitrack.model.AppData;
import com.iitrack.model.Claim;
import com.iitrack.model.Conversation;
import com.iitrack.model.Item;
import com.iitrack.model.Notification;
import com.iitrack.model.UndoAction;
import com.iitrack.model.User;
import com.iitrack.structures.LinkedItemList;
import com.iitrack.structures.LinkedMessageList;
import com.iitrack.structures.SimpleQueue;
import com.iitrack.structures.SimpleStack;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * All the board's rules in one place, kept free of JavaFX so they can be tested without a window.
 * Linked list: reports and chat history. Queue: claim lines. Stack: undo and recently viewed.
 */
public class BoardService {
    private static final int MAX_UNDO = 25, MAX_RECENT = 6;
    private final DataStore store;

    public BoardService(DataStore store) { this.store = store; }

    private AppData data() { return store.data(); }

    // ---- display helpers ------------------------------------------------------------------
    public static String handleOf(User user) {
        return user == null ? "@unknown" : "@" + user.getEmail().split("@")[0];
    }

    public static String ordinal(int n) {
        int mod100 = n % 100;
        if (mod100 >= 11 && mod100 <= 13) return n + "th";
        return n + switch (n % 10) { case 1 -> "st"; case 2 -> "nd"; case 3 -> "rd"; default -> "th"; };
    }

    public User user(String id) {
        return data().getUsers().stream().filter(u -> u.getId().equals(id)).findFirst().orElse(null);
    }

    public Item findItem(String id) { return new LinkedItemList(data().getItems()).findById(id); }

    // ---- reports (linked list) ------------------------------------------------------------
    /** Adds a report at the head of the list, gives it a #IIT number, and auto-matches it. */
    public List<Matcher.Match> addReport(Item item) {
        if (item.getRef() == null || item.getRef().isBlank()) item.setRef(String.format("IIT-%04d", data().nextRefNumber()));
        LinkedItemList list = new LinkedItemList(data().getItems());
        list.insertAtHead(item);
        data().getItems().clear();
        data().getItems().addAll(list.toList());
        List<Matcher.Match> matches = Matcher.findMatches(item, data().getItems());
        if (!matches.isEmpty()) {
            notify(item.getOwnerId(), "Possible Matches Found! " + matches.size() + " " + matches.get(0).item().getType()
                    + " report" + (matches.size() > 1 ? "s" : "") + " may match “" + item.getName() + "”",
                    Notification.View.ITEM, item.getId(), false);
            matches.stream().limit(3).forEach(m -> notify(m.item().getOwnerId(), "“" + item.getName()
                    + "” was just reported and may match your " + m.item().getType() + " report “" + m.item().getName() + "”",
                    Notification.View.ITEM, m.item().getId(), false));
        }
        store.save();
        return matches;
    }

    public void saveChanges() { store.save(); }

    public List<Matcher.Match> matchesFor(Item item) { return Matcher.findMatches(item, data().getItems()); }

    // ---- undo (stack) ---------------------------------------------------------------------
    private void record(UndoAction action) {
        SimpleStack<UndoAction> stack = new SimpleStack<>(data().getUndoActions());
        stack.push(action);
        List<UndoAction> kept = stack.toListOldestFirst();
        data().getUndoActions().clear();
        data().getUndoActions().addAll(kept.subList(Math.max(0, kept.size() - MAX_UNDO), kept.size()));
    }

    public UndoAction peekUndo() { return new SimpleStack<>(data().getUndoActions()).peek(); }
    public int undoDepth() { return data().getUndoActions().size(); }

    /** Pops the newest action and puts things back the way they were. */
    public UndoAction undoLast() {
        SimpleStack<UndoAction> stack = new SimpleStack<>(data().getUndoActions());
        UndoAction action = stack.pop();
        if (action == null) return null;
        data().getUndoActions().clear();
        data().getUndoActions().addAll(stack.toListOldestFirst());
        if (action.getType() == UndoAction.Type.DELETE) {
            int index = Math.min(action.getDeletedIndex(), data().getItems().size());
            data().getItems().add(index, action.getDeletedItem());
        } else {
            Item item = findItem(action.getItemId());
            if (item != null) {
                item.setStatus(action.getPreviousStatus());
                item.setReturnedTo(action.getPreviousReturnedTo());
                item.setApprovedClaim(action.getPreviousApprovedClaim());
                item.getClaims().clear();
                item.getClaims().addAll(action.getPreviousClaims());
            }
        }
        store.save();
        return action;
    }

    public Item deleteReport(Item item) {
        int index = data().getItems().indexOf(item);
        LinkedItemList list = new LinkedItemList(data().getItems());
        Item deleted = list.deleteById(item.getId());
        if (deleted == null) return null;
        record(UndoAction.deletion(deleted, Math.max(0, index)));
        data().getItems().clear();
        data().getItems().addAll(list.toList());
        store.save();
        return deleted;
    }

    /**
     * Closing a report as Returned.
     * Lost item: the owner got it back (any time while open).
     * Found item: only after a claimant was approved AND the finder confirms the handoff really happened.
     */
    public boolean markReturned(Item item) {
        boolean allowed = "found".equals(item.getType()) ? item.isClaimed() : item.isOpen();
        if (!allowed) return false;
        record(UndoAction.statusChange(item, "found".equals(item.getType())
                ? "Confirmed the handoff of “" + item.getName() + "”" : "Marked “" + item.getName() + "” as Returned"));
        item.setStatus("Returned");
        store.save();
        return true;
    }

    /** The handoff fell through: the approved person goes back to the front of the line and the item is open again. */
    public Claim reopenClaim(Item item) {
        Claim approved = item.getApprovedClaim();
        if (!item.isClaimed() || approved == null) return null;
        record(UndoAction.statusChange(item, "Reopened the claim on “" + item.getName() + "”"));
        item.getClaims().add(0, approved);
        item.setStatus("Open");
        item.setReturnedTo("");
        item.setApprovedClaim(null);
        notify(approved.userId(), "The handoff of “" + item.getName() + "” was cancelled by the finder, so you are back in the claim line.",
                Notification.View.ITEM, item.getId(), false);
        store.save();
        return approved;
    }

    // ---- who may chat ---------------------------------------------------------------------
    private boolean hasChat(String itemId, String a, String b) {
        return data().getConversations().stream().anyMatch(c -> c.getItemId().equals(itemId)
                && c.getMemberIds().contains(a) && (b == null || c.getMemberIds().contains(b)));
    }

    /**
     * Lost item: anyone can reach the owner. Found item: only people in the claim line (or the person it was returned to),
     * so the finder's private question is answered first. Chats that already exist keep working.
     */
    public boolean canMessage(Item item, User user) {
        if (item == null || user == null || item.getOwnerId().equals(user.getId())) return false;
        if ("lost".equals(item.getType())) return true;
        return claimPosition(item, user.getId()) >= 0 || user.getId().equals(item.getReturnedTo())
                || hasChat(item.getId(), user.getId(), item.getOwnerId());
    }

    /** The finder may message anyone who is (or was) in the claim line of their Found item. */
    public boolean canMessageClaimant(Item item, User owner, String claimantId) {
        if (item == null || owner == null || !"found".equals(item.getType()) || !item.getOwnerId().equals(owner.getId())
                || claimantId.equals(owner.getId())) return false;
        return claimPosition(item, claimantId) >= 0 || claimantId.equals(item.getReturnedTo())
                || hasChat(item.getId(), claimantId, owner.getId());
    }

    // ---- claims (queue) -------------------------------------------------------------------
    public int claimPosition(Item item, String userId) {
        for (int i = 0; i < item.getClaims().size(); i++) if (item.getClaims().get(i).userId().equals(userId)) return i;
        return -1;
    }

    /** Joins the END of the claim line with an answer to the finder's question. */
    public boolean joinClaimLine(Item item, User claimant, String answer) {
        if (!"found".equals(item.getType()) || !item.isOpen() || item.getOwnerId().equals(claimant.getId())
                || claimPosition(item, claimant.getId()) >= 0) return false;
        SimpleQueue<Claim> queue = new SimpleQueue<>(item.getClaims());
        queue.enqueue(new Claim(claimant.getId(), answer == null ? "" : answer.trim(), LocalDateTime.now()));
        item.getClaims().clear();
        item.getClaims().addAll(queue.toList());
        notify(item.getOwnerId(), handleOf(claimant) + " joined the claim line for “" + item.getName() + "”",
                Notification.View.VERIFY, item.getId(), false);
        store.save();
        return true;
    }

    /** Approves the person at the FRONT of the line. The item becomes Claimed; it is Returned only once the finder confirms the handoff. */
    public Claim approveFront(Item item) {
        SimpleQueue<Claim> queue = new SimpleQueue<>(item.getClaims());
        Claim front = queue.peek();
        if (front == null || !item.isOpen()) return null;
        record(UndoAction.statusChange(item, "Approved " + handleOf(user(front.userId())) + " on “" + item.getName() + "”"));
        queue.dequeue();
        item.getClaims().clear();
        item.getClaims().addAll(queue.toList());
        item.setStatus("Claimed");
        item.setReturnedTo(front.userId());
        item.setApprovedClaim(front);
        notify(front.userId(), "Your claim on “" + item.getName() + "” was approved. Message the finder to arrange the handoff.",
                Notification.View.ITEM, item.getId(), false);
        store.save();
        return front;
    }

    /** Rejects the person at the front of the line; the next claimant moves up. */
    public Claim rejectFront(Item item) {
        SimpleQueue<Claim> queue = new SimpleQueue<>(item.getClaims());
        Claim front = queue.peek();
        if (front == null || !item.isOpen()) return null;
        record(UndoAction.statusChange(item, "Rejected " + handleOf(user(front.userId())) + " on “" + item.getName() + "”"));
        queue.dequeue();
        item.getClaims().clear();
        item.getClaims().addAll(queue.toList());
        notify(front.userId(), "Your answer for “" + item.getName() + "” did not match, so your claim was declined.",
                Notification.View.ITEM, item.getId(), false);
        store.save();
        return front;
    }

    /** A hint for the finder only. The finder always makes the final call. */
    public static boolean looksRight(String given, String correct) {
        String a = normalize(given), b = normalize(correct);
        return !a.isEmpty() && !b.isEmpty() && (a.equals(b) || a.contains(b) || b.contains(a));
    }

    private static String normalize(String text) {
        return text == null ? "" : text.toLowerCase().replaceAll("[^a-z0-9]+", " ").trim();
    }

    // ---- recently viewed (stack, newest on top) -------------------------------------------
    public void recordView(String userId, String itemId) {
        List<String> kept = new ArrayList<>(data().getRecentViews().getOrDefault(userId, List.of()));
        kept.remove(itemId);
        SimpleStack<String> stack = new SimpleStack<>(kept);
        stack.push(itemId);
        List<String> all = stack.toListOldestFirst();
        data().getRecentViews().put(userId, new ArrayList<>(all.subList(Math.max(0, all.size() - MAX_RECENT), all.size())));
        store.save();
    }

    public List<Item> recentViews(String userId) {
        SimpleStack<String> stack = new SimpleStack<>(data().getRecentViews().getOrDefault(userId, List.of()));
        List<Item> items = new ArrayList<>();
        for (String id : stack.toListNewestFirst()) {
            Item item = findItem(id);
            if (item != null) items.add(item);
        }
        return items;
    }

    // ---- notifications --------------------------------------------------------------------
    public Notification notify(String userId, String text, Notification.View view, String targetId, boolean merge) {
        if (merge) {
            for (Notification n : data().getNotifications()) {
                if (n.getUserId().equals(userId) && !n.isRead() && n.getView() == view && n.getTargetId().equals(targetId)) {
                    n.setText(text);
                    n.setDate(LocalDateTime.now());
                    return n;
                }
            }
        }
        Notification note = new Notification("n-" + UUID.randomUUID(), userId, text, view, targetId, LocalDateTime.now());
        data().getNotifications().add(note);
        return note;
    }

    public int unreadCount(String userId) {
        return (int) data().getNotifications().stream().filter(n -> n.getUserId().equals(userId) && !n.isRead()).count();
    }

    /** Newest first. */
    public List<Notification> notificationsFor(String userId) {
        return data().getNotifications().stream().filter(n -> n.getUserId().equals(userId))
                .sorted(Comparator.comparing(Notification::getDate).reversed()).toList();
    }

    public void markRead(Notification note) { note.setRead(true); store.save(); }

    public void markAllRead(String userId) {
        data().getNotifications().stream().filter(n -> n.getUserId().equals(userId)).forEach(n -> n.setRead(true));
        store.save();
    }

    public void markChatRead(String userId, String conversationId) {
        boolean changed = false;
        for (Notification n : data().getNotifications()) {
            if (n.getUserId().equals(userId) && !n.isRead() && n.getView() == Notification.View.CHAT
                    && n.getTargetId().equals(conversationId)) { n.setRead(true); changed = true; }
        }
        if (changed) store.save();
    }

    // ---- chat (linked list, appended at the tail) -----------------------------------------
    public boolean sendMessage(Conversation conversation, User sender, String text) {
        if (text == null || text.isBlank()) return false;
        LinkedMessageList history = new LinkedMessageList(conversation.getMessages());
        history.append(new Conversation.Message("message-" + UUID.randomUUID(), sender.getId(), text.trim(), LocalDateTime.now()));
        conversation.getMessages().clear();
        conversation.getMessages().addAll(history.toList());
        conversation.getMemberIds().stream().filter(id -> !id.equals(sender.getId())).forEach(id ->
                notify(id, "New message from " + handleOf(sender), Notification.View.CHAT, conversation.getId(), true));
        store.save();
        return true;
    }
}
