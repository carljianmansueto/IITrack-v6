package com.iitrack.ui;

import com.iitrack.algorithms.ItemAlgorithms;
import com.iitrack.algorithms.ItemAlgorithms.Run;
import com.iitrack.model.Catalog;
import com.iitrack.model.Claim;
import com.iitrack.model.UndoAction;
import com.iitrack.model.Conversation;
import com.iitrack.model.Item;
import com.iitrack.model.User;
import com.iitrack.service.AuthService;
import com.iitrack.service.BoardService;
import com.iitrack.service.ImageService;
import com.iitrack.service.Matcher;
import com.iitrack.structures.LinkedMessageList;
import com.iitrack.structures.SimpleStack;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

public final class MainViews {
    private static final List<String> CATEGORIES = Catalog.CATEGORIES;
    private static final List<String> LOCATIONS = Catalog.LOCATIONS;

    private MainViews() {}

    public static Node home(AppController app) {
        VBox page = ViewUtils.page();
        VBox hero = new VBox(12);
        hero.getStyleClass().add("hero");
        Label greeting = ViewUtils.title("Hey " + firstName(app.currentUser().getName()) + ", lost anything lately?");
        greeting.getStyleClass().add("hero-heading");
        HBox actions = new HBox(12,
                ViewUtils.button("I Lost Something", "primary", () -> app.showReport("lost", null)),
                ViewUtils.button("I Found Something", "maroon", () -> app.showReport("found", null)));
        hero.getChildren().addAll(ViewUtils.eyebrow("The MSU-IIT campus clue board"), greeting,
                wrap("Report it, track it, and turn small campus mysteries into happy reunions."), actions);

        TextField quickSearch = new TextField();
        quickSearch.setPromptText("Try “blue ID” or “library”…");
        FlowPane cards = itemGrid();
        cards.setPrefWrapLength(720);
        Runnable render = () -> fillCards(cards, ItemAlgorithms.linearSearch(
                app.store().data().getItems(), quickSearch.getText()).items(), app);
        quickSearch.textProperty().addListener((observable, oldValue, newValue) -> render.run());
        render.run();

        // Recently viewed is a Stack (LIFO): the item opened last sits on top.
        VBox recent = new VBox(8, ViewUtils.sectionHeader("Recently viewed", null));
        recent.getStyleClass().add("recent-box");
        recent.setPrefWidth(230);
        recent.setMinWidth(230);
        Label stackNote = new Label("Stack · newest on top");
        stackNote.getStyleClass().add("muted");
        recent.getChildren().add(stackNote);
        List<Item> viewed = app.board().recentViews(app.currentUser().getId());
        if (viewed.isEmpty()) recent.getChildren().add(wrap("Items you open will pile up here."));
        for (int index = 0; index < viewed.size(); index++) {
            Item item = viewed.get(index);
            Button entry = ViewUtils.button((index == 0 ? "TOP · " : "") + item.getName() + "\n#" + item.getRef()
                    + " · " + item.getType(), index == 0 ? "gold" : "secondary", () -> app.showItem(item));
            entry.setMaxWidth(Double.MAX_VALUE);
            entry.setWrapText(true);
            recent.getChildren().add(entry);
        }
        HBox feed = new HBox(24, cards, recent);
        HBox.setHgrow(cards, Priority.ALWAYS);
        feed.setAlignment(Pos.TOP_LEFT);

        long returned = app.store().data().getItems().stream().filter(item -> item.getStatus().equals("Returned")).count();
        long open = app.store().data().getItems().stream().filter(item -> item.getStatus().equals("Open")).count();
        HBox stats = new HBox(1, stat(returned, "items reunited"), stat(open, "still waiting"),
                stat(app.store().data().getItems().size(), "total reports"));
        stats.getStyleClass().add("stats");
        page.getChildren().addAll(hero, quickSearch,
                ViewUtils.sectionHeader("Latest campus clues", ViewUtils.button("More filters", "secondary", app::showSearch)),
                feed, stats);
        return page;
    }

    private record FilterState(String keyword, String type, String category, String location, String status,
                               String sort) {}

    public static Node search(AppController app) {
        VBox page = ViewUtils.page();
        TextField keyword = new TextField();
        keyword.setPromptText("Keyword, or a report ID like #IIT-0012");
        ComboBox<String> type = combo("All types", List.of("All types", "lost", "found"));
        ComboBox<String> category = combo("All categories", withAll("All categories", CATEGORIES));
        ComboBox<String> location = combo("All locations", withAll("All locations", LOCATIONS));
        ComboBox<String> status = combo("Any status", List.of("Any status", "Open", "Claimed", "Returned"));
        ComboBox<String> sort = combo("Newest First", List.of("Newest First", "Oldest First", "Alphabetical (A–Z)",
                "Alphabetical (Z–A)", "Most Claims"));
        FlowPane cards = itemGrid();
        Label count = new Label();
        count.getStyleClass().add("section-title");

        boolean[] muted = {false};
        Runnable render = () -> {
            if (muted[0]) return;
            List<Item> all = app.store().data().getItems();
            String text = keyword.getText().trim();
            String ref = ItemAlgorithms.normalizeRef(text);
            List<Item> rows;
            if (ref != null) {
                // Exact lookup by report ID: binary search needs a sorted list, so merge sort by #IIT first.
                Run sortedByRef = ItemAlgorithms.sortByRef(all);
                Run hit = ItemAlgorithms.binarySearchByRef(sortedByRef.items(), ref);
                rows = hit.items();
            } else {
                Run linear = ItemAlgorithms.linearSearch(all, text);
                rows = linear.items();
            }
            rows = rows.stream().filter(matches(type.getValue(), "All types", Item::getType))
                    .filter(matches(category.getValue(), "All categories", Item::getCategory))
                    .filter(matches(location.getValue(), "All locations", Item::getLocation))
                    .filter(matches(status.getValue(), "Any status", Item::getStatus)).toList();
            Comparator<Item> base = switch (sort.getValue()) {
                case "Oldest First" -> Comparator.comparing(Item::getDate);
                case "Alphabetical (A–Z)" -> Comparator.comparing(Item::getName, String.CASE_INSENSITIVE_ORDER);
                case "Alphabetical (Z–A)" -> Comparator.comparing(Item::getName, String.CASE_INSENSITIVE_ORDER).reversed();
                case "Most Claims" -> Comparator.comparingInt((Item item) -> item.getClaims().size()).reversed();
                default -> Comparator.comparing(Item::getDate).reversed();
            };
            Comparator<Item> comparator = base.thenComparing(Item::getId);
            // No picker: alphabetical orders use Quick Sort, the rest use (stable) Merge Sort.
            boolean alphabetical = sort.getValue().startsWith("Alphabetical");
            Run sorted = alphabetical ? ItemAlgorithms.quickSort(rows, comparator) : ItemAlgorithms.mergeSort(rows, comparator);
            count.setText("Found " + sorted.items().size() + (sorted.items().size() == 1 ? " match" : " matches"));
            fillCards(cards, sorted.items(), app);
        };
        keyword.textProperty().addListener((o, oldValue, newValue) -> render.run());
        List.of(type, category, location, status, sort).forEach(box ->
                box.valueProperty().addListener((o, oldValue, newValue) -> render.run()));

        // "Clear filters" pushes the current filters on a Stack, so the last clear can be undone (LIFO).
        SimpleStack<FilterState> cleared = new SimpleStack<>(List.of());
        Supplier<FilterState> snapshot = () -> new FilterState(keyword.getText(), type.getValue(), category.getValue(),
                location.getValue(), status.getValue(), sort.getValue());
        FilterState defaults = new FilterState("", "All types", "All categories", "All locations", "Any status",
                "Newest First");
        Consumer<FilterState> apply = state -> {
            muted[0] = true;
            keyword.setText(state.keyword());
            type.setValue(state.type());
            category.setValue(state.category());
            location.setValue(state.location());
            status.setValue(state.status());
            sort.setValue(state.sort());
            muted[0] = false;
            render.run();
        };
        Button undoClear = ViewUtils.button("Undo clear", "secondary", () -> {});
        undoClear.setVisible(false);
        undoClear.managedProperty().bind(undoClear.visibleProperty());
        undoClear.setOnAction(event -> {
            FilterState previous = cleared.pop();
            if (previous != null) apply.accept(previous);
            undoClear.setVisible(!cleared.isEmpty());
        });
        Button clear = ViewUtils.button("Clear filters", "secondary", () -> {
            if (!snapshot.get().equals(defaults)) cleared.push(snapshot.get());
            apply.accept(defaults);
            undoClear.setVisible(!cleared.isEmpty());
        });

        GridPane filters = new GridPane();
        filters.setHgap(12);
        filters.setVgap(12);
        filters.getStyleClass().add("filter-bar");
        filters.add(keyword, 0, 0);
        filters.add(type, 1, 0);
        filters.add(category, 2, 0);
        filters.add(location, 0, 1);
        filters.add(status, 1, 1);
        filters.add(sort, 2, 1);
        filters.add(new HBox(10, undoClear, clear), 2, 2);
        render.run();
        page.getChildren().addAll(ViewUtils.title("Search the board"), filters, count, cards);
        return page;
    }

    public static Node report(AppController app, String requestedType, Item existing) {
        String type = requestedType != null ? requestedType : existing == null ? "lost" : existing.getType();
        boolean found = type.equals("found");
        VBox page = ViewUtils.page();
        VBox form = new VBox(12);
        form.getStyleClass().add("paper-card");
        form.setMaxWidth(760);

        TextField name = new TextField(existing == null ? "" : existing.getName());
        ComboBox<String> category = combo("Choose one", CATEGORIES);
        TextArea description = new TextArea(existing == null ? "" : existing.getDescription());
        description.setPrefRowCount(4);
        ComboBox<String> location = combo("Pick a landmark", LOCATIONS);
        DatePicker date = new DatePicker(existing == null ? LocalDate.now() : existing.getDate().toLocalDate());
        TextField storage = new TextField(existing == null ? "" : existing.getStorage());
        storage.setPromptText("e.g. Security Office");
        TextField locationDetail = new TextField(existing == null ? "" : existing.getLocationDetail());
        locationDetail.setPromptText("Type the place, e.g. Gymnasium or Main Gate");
        TextField verifyQuestion = new TextField(existing == null ? "" : existing.getVerifyQuestion());
        verifyQuestion.setPromptText("e.g. What is the name on the receipt?");
        TextField verifyAnswer = new TextField(existing == null ? "" : existing.getVerifyAnswer());
        Label error = new Label();
        error.getStyleClass().add("error");

        if (existing != null) {
            category.setValue(existing.getCategory());
            location.setValue(existing.getLocation());
        }

        // Photo upload: the chosen file is copied and shrunk into assets/uploads/ when the report is saved.
        File[] pendingPhoto = {null};
        boolean[] photoRemoved = {false};
        ImageView preview = new ImageView();
        preview.setFitWidth(180);
        preview.setFitHeight(120);
        preview.setPreserveRatio(true);
        preview.managedProperty().bind(preview.visibleProperty());
        Label photoNote = new Label();
        photoNote.getStyleClass().add("muted");
        Runnable showPhoto = () -> {
            File shown = pendingPhoto[0] != null ? pendingPhoto[0]
                    : existing != null && !photoRemoved[0] ? ImageService.resolve(existing.getImagePath()) : null;
            boolean has = shown != null && shown.exists();
            preview.setVisible(has);
            preview.setImage(has ? new Image(shown.toURI().toString(), 360, 240, true, true) : null);
            photoNote.setText(pendingPhoto[0] != null ? pendingPhoto[0].getName() + " (will be resized when you save)"
                    : has ? "Current photo" : "No photo yet. A custom illustration is used instead.");
        };
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Choose an item photo");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg", "*.gif"));
        Button uploadPhoto = ViewUtils.button("Upload Photo", "secondary", () -> {
            File selected = chooser.showOpenDialog(form.getScene().getWindow());
            if (selected != null) { pendingPhoto[0] = selected; photoRemoved[0] = false; showPhoto.run(); }
        });
        Button removePhoto = ViewUtils.button("Remove photo", "link", () -> {
            pendingPhoto[0] = null;
            photoRemoved[0] = true;
            showPhoto.run();
        });
        showPhoto.run();

        GridPane fields = new GridPane();
        fields.setHgap(14);
        fields.setVgap(14);
        addField(fields, "Item name", name, 0, 0);
        addField(fields, "Category", category, 1, 0);
        addField(fields, "Description", description, 0, 1, 2);
        addField(fields, "Campus location", location, 0, 2);
        addField(fields, "Date", date, 1, 2);
        // "Others" lets the reporter type any place that is not one of the listed colleges.
        VBox detailField = new VBox(6, new Label("Where exactly?"), locationDetail);
        detailField.managedProperty().bind(detailField.visibleProperty());
        detailField.setVisible("Others".equals(location.getValue()));
        location.valueProperty().addListener((o, oldValue, newValue) -> detailField.setVisible("Others".equals(newValue)));
        fields.add(detailField, 0, 3, 2, 1);
        int row = 4;
        if (found) {
            addField(fields, "Where is it now?", storage, 0, row++, 2);
            VBox secret = new VBox(8, ViewUtils.eyebrow("PRIVATE · Proof of ownership"),
                    new Label("Verification question"), verifyQuestion, new Label("Correct answer"), verifyAnswer,
                    wrap("Only you can see this. Claimants see the question, never the answer. "
                            + "Keep these details out of the public description."));
            secret.getStyleClass().add("secret-box");
            fields.add(secret, 0, row++, 2, 1);
        }
        VBox photoBox = new VBox(8, new HBox(10, uploadPhoto, removePhoto), preview, photoNote);
        addField(fields, "Photo (optional)", photoBox, 0, row, 2);

        Button submit = ViewUtils.button(existing == null ? "Pin This Report" : "Save Changes", "primary", () -> {
            if (name.getText().isBlank() || category.getValue() == null || location.getValue() == null
                    || description.getText().isBlank() || date.getValue() == null) {
                error.setText("Please complete every required field.");
                return;
            }
            if ("Others".equals(location.getValue()) && locationDetail.getText().isBlank()) {
                error.setText("Type where it was, since you picked Others.");
                return;
            }
            if (found && (verifyQuestion.getText().isBlank() || verifyAnswer.getText().isBlank())) {
                error.setText("Add a verification question and its correct answer so only the real owner can claim this.");
                return;
            }
            String imagePath = existing != null && !photoRemoved[0] ? existing.getImagePath() : "";
            if (pendingPhoto[0] != null) {
                try {
                    imagePath = ImageService.saveResized(pendingPhoto[0]);
                } catch (IOException exception) {
                    error.setText(exception.getMessage());
                    return;
                }
            }
            LocalDateTime when = date.getValue().equals(LocalDate.now()) ? LocalDateTime.now() : date.getValue().atTime(12, 0);
            if (existing == null) {
                Item item = new Item("item-" + java.util.UUID.randomUUID(), null, name.getText().trim(), type,
                        category.getValue(), location.getValue(), description.getText().trim(), when, "Open",
                        app.currentUser().getId(), app.currentUser().getName(), imagePath,
                        found ? storage.getText().trim() : "", 8.2287, 124.2453,
                        found ? verifyQuestion.getText().trim() : "", found ? verifyAnswer.getText().trim() : "");
                item.setLocationDetail("Others".equals(location.getValue()) ? locationDetail.getText() : "");
                List<Matcher.Match> matches = app.board().addReport(item);
                app.showItemInPlace(item);
                if (!matches.isEmpty()) {
                    ViewUtils.info("Possible Matches Found!", matches.size() + " " + matches.get(0).item().getType()
                            + " report" + (matches.size() > 1 ? "s" : "") + " may match yours. Scroll down on the report to see them.");
                }
            } else {
                existing.setName(name.getText().trim());
                existing.setCategory(category.getValue());
                existing.setLocation(location.getValue());
                existing.setLocationDetail("Others".equals(location.getValue()) ? locationDetail.getText() : "");
                existing.setDescription(description.getText().trim());
                existing.setDate(when);
                existing.setStorage(found ? storage.getText().trim() : "");
                existing.setVerifyQuestion(found ? verifyQuestion.getText().trim() : "");
                existing.setVerifyAnswer(found ? verifyAnswer.getText().trim() : "");
                existing.setImagePath(imagePath);
                app.board().saveChanges();
                app.showItemInPlace(existing);
            }
        });
        Button cancel = ViewUtils.button("Cancel", "secondary", app::back);
        form.getChildren().addAll(ViewUtils.button("← Back", "secondary", app::back),
                ViewUtils.eyebrow(found ? "Nice find, campus hero!" : "Where did it wander off?"),
                ViewUtils.title(existing == null ? "Report something " + type : "Edit your " + type + " report"),
                fields, error, new HBox(10, submit, cancel));
        page.getChildren().add(form);
        page.setAlignment(Pos.TOP_CENTER);
        return page;
    }

    public static Node itemDetails(AppController app, Item item) {
        VBox page = ViewUtils.page();
        if (item == null) {
            page.getChildren().addAll(ViewUtils.title("This clue went missing."),
                    wrap("The item was deleted or could not be found."));
            return page;
        }
        BoardService board = app.board();
        String me = app.currentUser().getId();
        boolean own = item.getOwnerId().equals(me), found = item.getType().equals("found");
        VBox details = new VBox(14);
        details.getStyleClass().add("paper-card");
        details.getChildren().addAll(ViewUtils.eyebrow(item.getType() + " · #" + item.getRef()), ViewUtils.title(item.getName()),
                wrap(item.getDescription()), facts(item));
        if (own && found) details.getChildren().add(wrap("Your verification question and answer are private. Only you can see them on the Verify screen."));

        if (found) {
            // The claim line is a Queue: first come, first checked.
            VBox line = new VBox(6, ViewUtils.eyebrow("Claim line · first come, first checked (Queue)"));
            line.getStyleClass().add("claim-box");
            Label help = new Label("People who say this item is theirs, in the order they asked. The finder checks each person's "
                    + "answer to the private question, one at a time, starting from the top.");
            help.setWrapText(true);
            help.getStyleClass().add("muted");
            line.getChildren().add(help);
            if (item.getClaims().isEmpty()) line.getChildren().add(new Label("Nobody has claimed this yet."));
            for (int index = 0; index < item.getClaims().size(); index++) {
                Claim claim = item.getClaims().get(index);
                line.getChildren().add(new Label(BoardService.ordinal(index + 1) + " in line: "
                        + BoardService.handleOf(board.user(claim.userId())) + (claim.userId().equals(me) ? " (you)" : "")));
            }
            if (!item.getReturnedTo().isBlank()) {
                line.getChildren().add(new Label((item.isClaimed() ? "Approved for " : "Returned to ")
                        + BoardService.handleOf(board.user(item.getReturnedTo())) + "." + (item.isClaimed() ? " Waiting for the handoff." : "")));
            }
            details.getChildren().add(line);
        }

        HBox actions = new HBox(10);
        actions.setAlignment(Pos.CENTER_LEFT);
        if (!own) {
            if (board.canMessage(item, app.currentUser())) {
                actions.getChildren().add(ViewUtils.button("Message " + (found ? "finder" : "owner"),
                        "gold", () -> app.showChat(app.openConversation(item))));
            } else if (item.isOpen()) {
                Label lock = new Label("Claim this to message the finder.");
                lock.getStyleClass().add("secret-box");
                actions.getChildren().add(lock);
            }
        }
        if (found && !own && item.isOpen() && board.claimPosition(item, me) < 0) {
            actions.getChildren().add(ViewUtils.button("Claim this", "primary", () -> app.claim(item)));
        }
        if (own) {
            actions.getChildren().add(ViewUtils.button("Edit", "secondary", () -> app.showReport(item.getType(), item)));
            if (!found && item.isOpen()) actions.getChildren().add(ViewUtils.button("Mark as Returned", "secondary", () -> {
                board.markReturned(item);
                app.showItem(item);
            }));
            if (found && item.isClaimed()) {
                actions.getChildren().add(ViewUtils.button("Confirm handoff", "primary", () -> {
                    if (!ViewUtils.confirm("Confirm the handoff?", "Only do this once the item is really in the owner's hands.")) return;
                    board.markReturned(item);
                    app.showItem(item);
                }));
                actions.getChildren().add(ViewUtils.button("Reopen claim", "secondary", () -> {
                    if (!ViewUtils.confirm("Reopen this claim?", "The person goes back to the front of the line and the item is open again.")) return;
                    board.reopenClaim(item);
                    app.showItem(item);
                }));
            }
            if (found && item.isOpen() && !item.getClaims().isEmpty()) {
                actions.getChildren().add(ViewUtils.button("Verify & approve claims (" + item.getClaims().size() + ")",
                        "primary", () -> app.showVerify(item)));
            }
            actions.getChildren().add(ViewUtils.button("Delete", "danger", () -> {
                if (!ViewUtils.confirm("Delete report?", "You can bring it back with Undo Last Action on My Reports.")) return;
                board.deleteReport(item);
                app.showReports();
            }));
        }
        UndoAction undo = board.peekUndo();
        if (undo != null) {
            actions.getChildren().add(ViewUtils.button("Undo last action", "secondary", () -> {
                board.undoLast();
                app.showItem(item);
            }));
        }
        details.getChildren().add(actions);
        if (undo != null) {
            Label next = new Label("Next undo: " + undo.getLabel());
            next.getStyleClass().add("muted");
            details.getChildren().add(next);
        }

        Node image = ViewUtils.imageOrIcon(item, 460, 460);
        HBox layout = new HBox(28, image, details);
        HBox.setHgrow(details, Priority.ALWAYS);
        page.getChildren().addAll(ViewUtils.button("← Back", "secondary", app::back), layout);

        List<Matcher.Match> matches = own ? board.matchesFor(item) : List.of();
        if (!matches.isEmpty()) {
            VBox section = new VBox(12, ViewUtils.sectionHeader("Possible matches", null),
                    wrap("Same category or location, plus shared keywords."));
            for (Matcher.Match match : matches) {
                Item other = match.item();
                VBox card = new VBox(6, new Label(other.getName() + "  ·  #" + other.getRef() + "  ·  " + other.getType()),
                        new Label(other.place() + " · " + other.getCategory()),
                        new Label(match.percent() + "% match · shared: " + (match.sharedKeywords().isEmpty() ? "none"
                                : String.join(", ", match.sharedKeywords().stream().limit(4).toList()))),
                        matchButtons(app, other));
                card.getStyleClass().add("paper-card");
                section.getChildren().add(card);
            }
            page.getChildren().add(section);
        }
        return page;
    }

    /** Finder-only screen: compare each claimant's answer with the correct one, strictly in line order. */
    public static Node verify(AppController app, Item item) {
        VBox page = ViewUtils.page();
        BoardService board = app.board();
        if (item == null || !item.getType().equals("found") || !item.getOwnerId().equals(app.currentUser().getId())) {
            page.getChildren().addAll(ViewUtils.title("Only the finder can verify claims."),
                    wrap("Open this screen from one of your own Found reports."),
                    ViewUtils.button("Back to My Reports", "secondary", app::showReports));
            return page;
        }
        HBox top = new HBox(10, ViewUtils.button("← My Reports", "secondary", app::showReports));
        UndoAction undo = board.peekUndo();
        if (undo != null) top.getChildren().add(ViewUtils.button("Undo last action", "secondary", () -> {
            board.undoLast();
            app.showVerify(item);
        }));
        page.getChildren().addAll(ViewUtils.eyebrow("Proof of ownership"), ViewUtils.title("Verify & approve claims"),
                new Label(item.getName() + "  ·  #" + item.getRef() + "  ·  " + item.getStatus()), top);

        Label question = new Label("Your question: " + (item.getVerifyQuestion().isBlank() ? "(none set)" : item.getVerifyQuestion()));
        Label answer = new Label("Correct answer: " + (item.getVerifyAnswer().isBlank() ? "(none set)" : item.getVerifyAnswer()));
        question.setWrapText(true);
        VBox secret = new VBox(6, ViewUtils.eyebrow("PRIVATE · Only you can see this"), question, answer);
        secret.getStyleClass().add("secret-box");
        page.getChildren().add(secret);
        if (item.isClaimed()) {
            User approved = board.user(item.getReturnedTo());
            Label note = new Label("Approved for " + BoardService.handleOf(approved) + ". Message them to arrange the handoff. "
                    + "When the item is really in their hands, confirm it here. Other claims wait until then.");
            note.setWrapText(true);
            HBox handoffButtons = new HBox(10,
                    ViewUtils.button("Confirm handoff (mark Returned)", "primary", () -> {
                        if (!ViewUtils.confirm("Confirm the handoff?", "Only do this once the item is really in the owner's hands.")) return;
                        board.markReturned(item);
                        app.showVerify(item);
                    }),
                    ViewUtils.button("Reopen claim", "secondary", () -> {
                        if (!ViewUtils.confirm("Reopen this claim?", "The person goes back to the front of the line and the item is open again.")) return;
                        board.reopenClaim(item);
                        app.showVerify(item);
                    }));
            if (approved != null && board.canMessageClaimant(item, app.currentUser(), approved.getId())) {
                handoffButtons.getChildren().add(ViewUtils.button("Message " + BoardService.handleOf(approved), "gold",
                        () -> app.showChat(app.openConversationWith(item, approved))));
            }
            VBox claimed = new VBox(10, note, handoffButtons);
            claimed.getStyleClass().add("claim-box");
            page.getChildren().add(claimed);
        } else if (!item.getReturnedTo().isBlank()) {
            Label done = new Label("Returned to " + BoardService.handleOf(board.user(item.getReturnedTo())) + ". The claim line is closed.");
            done.getStyleClass().add("claim-box");
            page.getChildren().add(done);
        }

        page.getChildren().add(ViewUtils.sectionHeader("Claim line · processed strictly in order (Queue)", null));
        if (item.getClaims().isEmpty()) page.getChildren().add(wrap("Nobody is in line yet. Claimants appear here in the order they joined."));
        for (int index = 0; index < item.getClaims().size(); index++) {
            Claim claim = item.getClaims().get(index);
            User claimant = board.user(claim.userId());
            boolean front = index == 0 && item.isOpen();
            boolean good = BoardService.looksRight(claim.answer(), item.getVerifyAnswer());
            Label who = new Label(BoardService.ordinal(index + 1) + " in line: " + BoardService.handleOf(claimant)
                    + (claimant == null ? "" : "  (" + claimant.getName() + ")") + " · joined " + ViewUtils.timeAgo(claim.date()));
            who.getStyleClass().add("card-title");
            Label given = new Label("Their answer: “" + (claim.answer().isBlank() ? "(no answer)" : claim.answer()) + "”   "
                    + (good ? "Looks like a match" : "Does not match"));
            given.getStyleClass().add(good ? "chip-good" : "chip-bad");
            VBox row = new VBox(8, who, given);
            row.getStyleClass().addAll("paper-card", front ? "verify-front" : "verify-wait");
            if (front) {
                String handle = BoardService.handleOf(claimant);
                row.getChildren().add(new HBox(10,
                        ViewUtils.button("Approve this person", "primary", () -> {
                            if (!ViewUtils.confirm("Approve " + handle + "?",
                                    "They will be told their claim is approved. The item is marked Returned only after you confirm the handoff.")) return;
                            board.approveFront(item);
                            app.showVerify(item);
                        }),
                        ViewUtils.button("Reject", "danger", () -> {
                            if (!ViewUtils.confirm("Reject " + handle + "?",
                                    "They will be told their answer did not match, and the next person moves up.")) return;
                            board.rejectFront(item);
                            app.showVerify(item);
                        })));
            } else {
                Label waiting = new Label(item.isOpen() ? "Waiting. Process " + BoardService.ordinal(index) + " first."
                        : item.isClaimed() ? "Paused until the handoff is done." : "Line closed.");
                waiting.getStyleClass().add("muted");
                row.getChildren().add(waiting);
            }
            if (claimant != null && board.canMessageClaimant(item, app.currentUser(), claimant.getId())) {
                row.getChildren().add(ViewUtils.button("Message " + BoardService.handleOf(claimant), "gold",
                        () -> app.showChat(app.openConversationWith(item, claimant))));
            }
            page.getChildren().add(row);
        }
        return page;
    }

    public static Node reports(AppController app) {
        VBox page = ViewUtils.page();
        FlowPane cards = itemGrid();
        ComboBox<String> filter = combo("All", List.of("All", "Lost", "Found", "Returned"));
        Runnable render = () -> {
            String selected = filter.getValue();
            List<Item> mine = app.store().data().getItems().stream()
                    .filter(item -> item.getOwnerId().equals(app.currentUser().getId()))
                    .filter(item -> selected.equals("All")
                            || selected.equals("Returned") && item.getStatus().equals("Returned")
                            || item.getType().equalsIgnoreCase(selected)).toList();
            fillCards(cards, mine, app);
        };
        filter.valueProperty().addListener((o, oldValue, newValue) -> render.run());
        render.run();

        // Undo Last Action pops a Stack, so the newest change is always the first one undone.
        BoardService board = app.board();
        UndoAction next = board.peekUndo();
        Button undo = ViewUtils.button("Undo last action", "secondary", () -> {
            UndoAction undone = board.undoLast();
            if (undone != null) ViewUtils.info("Undone", undone.getLabel());
            app.showReports();
        });
        undo.setDisable(next == null);
        HBox buttons = new HBox(10, undo, ViewUtils.button("New report", "primary", () -> app.showReport("lost", null)));
        page.getChildren().add(ViewUtils.sectionHeader("My reports", buttons));
        if (next != null) {
            Label hint = new Label("Next undo: " + next.getLabel() + " · " + board.undoDepth() + " on the stack");
            hint.getStyleClass().add("dsa-readout");
            page.getChildren().add(hint);
        }
        page.getChildren().addAll(filter, cards);
        return page;
    }

    public static Node chat(AppController app, Conversation requested) {
        VBox page = ViewUtils.page();
        List<Conversation> conversations = app.store().data().getConversations().stream()
                .filter(conversation -> conversation.getMemberIds().contains(app.currentUser().getId())).toList();
        Conversation active = requested != null ? requested : conversations.stream().findFirst().orElse(null);

        ListView<Conversation> list = new ListView<>(FXCollections.observableArrayList(conversations));
        list.setPrefWidth(300);
        list.setCellFactory(view -> new ListCell<>() {
            @Override protected void updateItem(Conversation conversation, boolean empty) {
                super.updateItem(conversation, empty);
                if (empty || conversation == null) setText(null);
                else {
                    Item item = app.findItem(conversation.getItemId());
                    String otherId = conversation.getMemberIds().stream().filter(id -> !id.equals(app.currentUser().getId()))
                            .findFirst().orElse("");
                    User other = app.board().user(otherId);
                    setText((other == null ? "Student" : other.getName()) + "\n" + (item == null ? "Campus chat" : item.getName()));
                }
            }
        });
        BorderPane conversationArea = new BorderPane();
        Runnable draw = () -> renderConversation(app, conversationArea, list.getSelectionModel().getSelectedItem());
        list.getSelectionModel().selectedItemProperty().addListener((o, oldValue, newValue) -> draw.run());
        if (active != null) list.getSelectionModel().select(active);
        else draw.run();

        SplitPane split = new SplitPane(list, conversationArea);
        split.setDividerPositions(.28);
        split.setMinHeight(570);
        page.getChildren().addAll(ViewUtils.title("Campus messages"), split);
        return page;
    }

    public static Node profile(AppController app) {
        VBox page = ViewUtils.page();
        User user = app.currentUser();
        long reports = app.store().data().getItems().stream().filter(item -> item.getOwnerId().equals(user.getId())).count();
        long returned = app.store().data().getItems().stream().filter(item -> item.getOwnerId().equals(user.getId())
                && item.getStatus().equals("Returned")).count();
        long claims = app.store().data().getItems().stream().filter(item -> app.board().claimPosition(item, user.getId()) >= 0).count();

        VBox summary = new VBox(12);
        summary.getStyleClass().add("paper-card");
        Label avatar = new Label(firstName(user.getName()).substring(0, 1).toUpperCase());
        avatar.getStyleClass().add("profile-avatar");
        summary.getChildren().addAll(avatar, ViewUtils.title(user.getName()), new Label(user.getEmail()),
                new Label("Joined " + user.getJoined().format(DateTimeFormatter.ofPattern("MMM d, yyyy"))),
                new HBox(1, stat(reports, "reports"), stat(returned, "returned"), stat(claims, "claims")));

        TextField name = new TextField(user.getName());
        PasswordField password = new PasswordField();
        password.setPromptText("Optional new password");
        Label error = new Label();
        error.getStyleClass().add("error");
        VBox editor = new VBox(12, ViewUtils.title("Edit profile"), name, password, error);
        editor.getStyleClass().add("paper-card");
        editor.getChildren().addAll(
                ViewUtils.button("Save changes", "primary", () -> {
                    if (name.getText().isBlank()) {
                        error.setText("Your display name cannot be empty.");
                        return;
                    }
                    if (!password.getText().isBlank() && !AuthService.validPassword(password.getText())) {
                        error.setText("Use 8+ characters with a letter and number.");
                        return;
                    }
                    user.setName(name.getText().trim());
                    app.store().data().getItems().stream().filter(item -> item.getOwnerId().equals(user.getId()))
                            .forEach(item -> item.setOwnerName(user.getName()));
                    if (!password.getText().isBlank()) AuthService.changePassword(user, password.getText());
                    app.store().save();
                    ViewUtils.info("Profile updated", "Your changes were saved.");
                    app.showProfile();
                }),
                ViewUtils.button("Back up data file", "secondary", () -> {
                    FileChooser saver = new FileChooser();
                    saver.setTitle("Save a backup of your IITrack data");
                    saver.setInitialFileName("iitrack-backup.dat");
                    File target = saver.showSaveDialog(editor.getScene().getWindow());
                    if (target == null) return;
                    try {
                        app.store().save();
                        Files.copy(app.store().file(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
                        ViewUtils.info("Backup saved", "Everything is also saved automatically to " + app.store().file());
                    } catch (IOException exception) {
                        ViewUtils.info("Backup failed", exception.getMessage());
                    }
                }),
                ViewUtils.button("Reset demo data", "secondary", () -> {
                    if (!ViewUtils.confirm("Reset IITrack?", "This replaces local reports, accounts, and chats.")) return;
                    app.store().reset();
                    app.signOut();
                }),
                ViewUtils.button("Delete my account", "danger", () -> {
                    if (!ViewUtils.confirm("Delete account?", "Your account and reports will be permanently removed.")) return;
                    app.store().data().getItems().removeIf(item -> item.getOwnerId().equals(user.getId()));
                    app.store().data().getItems().forEach(item -> item.getClaims().removeIf(claim -> claim.userId().equals(user.getId())));
                    app.store().data().getNotifications().removeIf(note -> note.getUserId().equals(user.getId()));
                    app.store().data().getUsers().remove(user);
                    app.store().save();
                    app.signOut();
                }),
                ViewUtils.button("Sign out", "link", app::signOut));
        HBox content = new HBox(24, summary, editor);
        HBox.setHgrow(summary, Priority.ALWAYS);
        HBox.setHgrow(editor, Priority.ALWAYS);
        page.getChildren().addAll(ViewUtils.title("Your campus ID card"), content);
        return page;
    }

    private static void renderConversation(AppController app, BorderPane area, Conversation conversation) {
        if (conversation == null) {
            area.setCenter(ViewUtils.title("Choose a conversation"));
            area.setBottom(null);
            return;
        }
        app.board().markChatRead(app.currentUser().getId(), conversation.getId());
        // The history is a linked list: new messages join at the tail, and showing the chat walks head to tail.
        LinkedMessageList history = new LinkedMessageList(conversation.getMessages());
        Item item = app.findItem(conversation.getItemId());
        String otherId = conversation.getMemberIds().stream().filter(id -> !id.equals(app.currentUser().getId())).findFirst().orElse("");
        User otherPerson = app.board().user(otherId);
        Label header = new Label((item == null ? "Campus chat" : item.getName()) + " with "
                + (otherPerson == null ? "a student" : otherPerson.getName()) + "   ·   linked list: "
                + history.size() + " message node" + (history.size() == 1 ? "" : "s"));
        header.getStyleClass().add("section-title");
        BorderPane.setMargin(header, new Insets(18));
        area.setTop(header);

        VBox messages = new VBox(10);
        messages.setPadding(new Insets(18));
        for (Conversation.Message message : history.toList()) {
            User from = app.board().user(message.senderId());
            Label bubble = new Label((message.senderId().equals(app.currentUser().getId()) ? "You"
                    : from == null ? "Student" : from.getName()) + "\n" + message.text() + "\n"
                    + message.date().format(DateTimeFormatter.ofPattern("MMM d · h:mm a")));
            bubble.setWrapText(true);
            bubble.getStyleClass().add("message");
            if (message.senderId().equals(app.currentUser().getId())) bubble.getStyleClass().add("mine");
            HBox line = new HBox(bubble);
            line.setAlignment(message.senderId().equals(app.currentUser().getId())
                    ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
            messages.getChildren().add(line);
        }
        ScrollPane scroll = new ScrollPane(messages);
        scroll.setFitToWidth(true);
        area.setCenter(scroll);

        TextField input = new TextField();
        input.setPromptText("Type a message…");
        Runnable send = () -> {
            if (app.board().sendMessage(conversation, app.currentUser(), input.getText())) {
                renderConversation(app, area, conversation);
            }
        };
        input.setOnAction(event -> send.run());
        Button sendButton = ViewUtils.button("Send", "primary", send);
        HBox composer = new HBox(10, input, sendButton);
        HBox.setHgrow(input, Priority.ALWAYS);
        composer.setPadding(new Insets(14));
        area.setBottom(composer);
    }

    private static GridPane facts(Item item) {
        GridPane facts = new GridPane();
        facts.setHgap(26);
        facts.setVgap(12);
        String[][] values = {
                {"Category", item.getCategory()}, {"Status", item.getStatus()},
                {"Location", item.place()}, {"Date", item.getDate().format(DateTimeFormatter.ofPattern("MMM d, yyyy"))},
                {"Reported by", item.getOwnerName()}, {"Now kept", item.getStorage().isBlank() ? "Not specified" : item.getStorage()}
        };
        for (int index = 0; index < values.length; index++) {
            VBox fact = new VBox(3, ViewUtils.eyebrow(values[index][0]), new Label(values[index][1]));
            facts.add(fact, index % 2, index / 2);
        }
        return facts;
    }

    private static FlowPane itemGrid() {
        FlowPane pane = new FlowPane(20, 20);
        pane.setPrefWrapLength(950);
        return pane;
    }

    private static void fillCards(FlowPane pane, List<Item> items, AppController app) {
        pane.getChildren().clear();
        if (items.isEmpty()) {
            VBox empty = new VBox(8, ViewUtils.title("Nothing here... yet."), wrap("Try loosening your filters."));
            empty.getStyleClass().add("empty");
            pane.getChildren().add(empty);
            return;
        }
        items.forEach(item -> pane.getChildren().add(ViewUtils.itemCard(app, item)));
    }

    private static VBox stat(long number, String text) {
        Label value = new Label(String.valueOf(number));
        value.getStyleClass().add("stat-number");
        VBox stat = new VBox(2, value, new Label(text));
        stat.getStyleClass().add("stat");
        return stat;
    }

    /** View, plus Message only when chatting about that item is allowed (Found items need a claim first). */
    private static HBox matchButtons(AppController app, Item other) {
        HBox buttons = new HBox(8, ViewUtils.button("View", "secondary", () -> app.showItem(other)));
        if (app.board().canMessage(other, app.currentUser())) {
            buttons.getChildren().add(ViewUtils.button("Message", "gold", () -> app.showChat(app.openConversation(other))));
        }
        return buttons;
    }

    private static Label wrap(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.getStyleClass().add("body-copy");
        return label;
    }

    private static String firstName(String name) {
        return name == null || name.isBlank() ? "there" : name.trim().split("\\s+")[0];
    }

    private static ComboBox<String> combo(String initial, List<String> values) {
        ComboBox<String> box = new ComboBox<>(FXCollections.observableArrayList(values));
        if (values.contains(initial)) box.setValue(initial);
        else box.setPromptText(initial);
        box.setMaxWidth(Double.MAX_VALUE);
        return box;
    }

    private static List<String> withAll(String first, List<String> values) {
        List<String> result = new ArrayList<>();
        result.add(first);
        result.addAll(values);
        return result;
    }

    private static Predicate<Item> matches(String selected, String all, java.util.function.Function<Item, String> getter) {
        return item -> selected == null || selected.equals(all) || getter.apply(item).equalsIgnoreCase(selected);
    }

    private static void addField(GridPane grid, String label, Node field, int column, int row) {
        addField(grid, label, field, column, row, 1);
    }

    private static void addField(GridPane grid, String label, Node field, int column, int row, int span) {
        VBox wrapper = new VBox(5, ViewUtils.eyebrow(label), field);
        GridPane.setHgrow(wrapper, Priority.ALWAYS);
        grid.add(wrapper, column, row, span, 1);
    }
}
