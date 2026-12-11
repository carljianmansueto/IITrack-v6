package com.iitrack.ui;

import com.iitrack.data.DataStore;
import com.iitrack.model.Conversation;
import com.iitrack.model.Item;
import com.iitrack.model.Notification;
import com.iitrack.model.User;
import com.iitrack.service.BoardService;
import com.iitrack.structures.LinkedItemList;
import javafx.geometry.Insets;
import javafx.geometry.Side;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.Group;
import javafx.stage.Stage;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

public class AppController {
    private final Stage stage;
    private final DataStore store = new DataStore();
    private final BoardService board = new BoardService(store);
    private User currentUser;
    private Runnable currentView;
    /** Screens we came from, newest on top, so Back returns to where you were (a Stack again). */
    private final java.util.ArrayDeque<Runnable> backStack = new java.util.ArrayDeque<>();
    private boolean replaying;

    public AppController(Stage stage) {
        this.stage = stage;
        stage.setTitle("IITrack — Campus Lost & Found");
        stage.setMinWidth(960);
        stage.setMinHeight(680);
    }

    public DataStore store() { return store; }
    public BoardService board() { return board; }
    public User currentUser() { return currentUser; }
    public void setCurrentUser(User user) { currentUser = user; }

    public void showLanding() { setScene(AuthViews.landing(this)); }
    public void showSignIn() { setScene(AuthViews.signIn(this)); }
    public void showSignUp() { setScene(AuthViews.signUp(this)); }
    public void showHome() { showInShell("Home", () -> MainViews.home(this)); }
    public void showSearch() { showInShell("Search", () -> MainViews.search(this)); }
    public void showReport(String type, Item item) { showInShell("Report", () -> MainViews.report(this, type, item)); }
    public void showItem(Item item) {
        if (item != null && currentUser != null) board.recordView(currentUser.getId(), item.getId());
        showInShell("Item details", () -> MainViews.itemDetails(this, item));
    }
    /** Shows an item in place of the current screen, so Back skips the form that created it. */
    public void showItemInPlace(Item item) {
        replaying = true;
        try { showItem(item); } finally { replaying = false; }
    }
    public void showVerify(Item item) { showInShell("My Reports", () -> MainViews.verify(this, item)); }
    /** Re-draws whatever screen is showing so counts, badges and lists are up to date. */
    public void refresh() { replay(currentView); }

    /** Goes back to the previous screen, or Home when there is none. */
    public void back() {
        Runnable previous = backStack.poll();
        if (previous == null) showHome(); else replay(previous);
    }

    private void replay(Runnable view) {
        if (view == null) return;
        replaying = true;
        try { view.run(); } finally { replaying = false; }
    }

    /** Asks the finder's verification question, then joins the end of the claim line. */
    public void claim(Item item) {
        String answer = "";
        if (!item.getVerifyQuestion().isBlank()) {
            Optional<String> given = ViewUtils.askClaimAnswer(item);
            if (given.isEmpty()) return;
            answer = given.get();
        }
        if (board.joinClaimLine(item, currentUser, answer)) {
            ViewUtils.info("You’re in line", "You are " + BoardService.ordinal(board.claimPosition(item, currentUser.getId()) + 1)
                    + " in the claim line. The finder will compare your answer.");
        }
        refresh();
    }
    public void showReports() { showInShell("My Reports", () -> MainViews.reports(this)); }
    public void showChat(Conversation conversation) { showInShell("Chat", () -> MainViews.chat(this, conversation)); }
    public void showProfile() { showInShell("Profile", () -> MainViews.profile(this)); }

    public Item findItem(String id) {
        return new LinkedItemList(store.data().getItems()).findById(id);
    }

    /** A claimant (or anyone, for a Lost item) opening a chat with the person who posted the item. */
    public Conversation openConversation(Item item) { return conversationBetween(item, item.getOwnerId()); }

    /** The finder opening a chat with one of the people in their claim line. */
    public Conversation openConversationWith(Item item, User other) { return conversationBetween(item, other.getId()); }

    private Conversation conversationBetween(Item item, String otherId) {
        Conversation existing = store.data().getConversations().stream()
                .filter(conversation -> conversation.getItemId().equals(item.getId())
                        && conversation.getMemberIds().contains(currentUser.getId())
                        && conversation.getMemberIds().contains(otherId))
                .findFirst().orElse(null);
        if (existing != null) return existing;
        Conversation created = new Conversation("conversation-" + UUID.randomUUID(), item.getId(),
                List.of(currentUser.getId(), otherId));
        store.data().getConversations().add(created);
        store.save();
        return created;
    }

    public void signOut() {
        currentUser = null;
        currentView = null;
        backStack.clear();
        showLanding();
    }

    private void showInShell(String active, Supplier<Node> content) {
        if (currentUser == null) {
            showSignIn();
            return;
        }
        if (currentView != null && !replaying) {
            backStack.push(currentView);
            while (backStack.size() > 30) backStack.removeLast();
        }
        currentView = () -> showInShell(active, content);
        BorderPane root = new BorderPane();
        root.getStyleClass().add("app-shell");
        root.setTop(navigation(active));

        ScrollPane scroll = new ScrollPane(content.get());
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("page-scroll");
        root.setCenter(scroll);
        setScene(root);
    }

    private Node navigation(String active) {
        HBox navigation = new HBox(8);
        navigation.setAlignment(Pos.CENTER_LEFT);
        navigation.setPadding(new Insets(14, 24, 14, 24));
        navigation.getStyleClass().add("top-nav");

        Label brand = new Label("IITrack.");
        brand.getStyleClass().add("brand");
        navigation.getChildren().add(brand);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        navigation.getChildren().add(spacer);

        navigation.getChildren().addAll(
                navButton("Home", active, this::showHome),
                navButton("Search", active, this::showSearch),
                navButton("Chat", active, () -> showChat(null)),
                navButton("My Reports", active, this::showReports),
                bell(),
                navButton(currentUser.getName().substring(0, 1).toUpperCase(), active, this::showProfile)
        );
        return navigation;
    }

    /** Bell icon with a gold counter of unread notifications. Click it for the activity feed. */
    private Node bell() {
        SVGPath icon = new SVGPath();
        icon.setContent("M6 9A6 6 0 0 1 18 9C18 15 20 16 20 17H4C4 16 6 15 6 9 M10 21H14");
        icon.setFill(Color.TRANSPARENT);
        icon.setStroke(Color.web("#fff3d4"));
        icon.setStrokeWidth(1.8);
        icon.setStrokeLineCap(StrokeLineCap.ROUND);
        icon.setStrokeLineJoin(StrokeLineJoin.ROUND);
        Button button = new Button();
        button.setGraphic(new Group(icon));
        button.getStyleClass().add("nav-button");
        int unread = board.unreadCount(currentUser.getId());
        StackPane holder = new StackPane(button);
        if (unread > 0) {
            Label badge = new Label(String.valueOf(unread));
            badge.getStyleClass().add("badge-gold-count");
            badge.setMouseTransparent(true);
            StackPane.setAlignment(badge, Pos.TOP_RIGHT);
            holder.getChildren().add(badge);
        }
        button.setOnAction(event -> {
            ContextMenu menu = new ContextMenu();
            List<Notification> notes = board.notificationsFor(currentUser.getId());
            if (notes.isEmpty()) menu.getItems().add(new MenuItem("All quiet. No new clues!"));
            notes.stream().limit(8).forEach(note -> {
                String text = note.getText().length() > 70 ? note.getText().substring(0, 67) + "…" : note.getText();
                MenuItem entry = new MenuItem((note.isRead() ? "   " : "• ") + text + "  ·  " + ViewUtils.timeAgo(note.getDate()));
                entry.setOnAction(e -> open(note));
                menu.getItems().add(entry);
            });
            if (unread > 0) {
                MenuItem all = new MenuItem("Mark all as read");
                all.setOnAction(e -> { board.markAllRead(currentUser.getId()); refresh(); });
                menu.getItems().addAll(new SeparatorMenuItem(), all);
            }
            menu.show(button, Side.BOTTOM, 0, 4);
        });
        return holder;
    }

    private void open(Notification note) {
        board.markRead(note);
        switch (note.getView()) {
            case CHAT -> showChat(store.data().getConversations().stream()
                    .filter(c -> c.getId().equals(note.getTargetId())).findFirst().orElse(null));
            case VERIFY -> {
                Item item = findItem(note.getTargetId());
                if (item != null && item.getOwnerId().equals(currentUser.getId())) showVerify(item); else refresh();
            }
            case ITEM -> {
                Item item = findItem(note.getTargetId());
                if (item != null) showItem(item); else refresh();
            }
        }
    }

    private Button navButton(String text, String active, Runnable action) {
        Button button = new Button(text);
        button.getStyleClass().add("nav-button");
        if (text.equals(active)) button.getStyleClass().add("active");
        button.setOnAction(event -> action.run());
        return button;
    }

    private void setScene(Node root) {
        Scene scene = new Scene((javafx.scene.Parent) root, 1180, 780);
        scene.getStylesheets().add(getClass().getResource("/com/iitrack/app.css").toExternalForm());
        stage.setScene(scene);
        stage.show();
    }
}
