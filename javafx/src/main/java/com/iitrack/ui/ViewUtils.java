package com.iitrack.ui;

import com.iitrack.model.Item;
import com.iitrack.service.BoardService;
import com.iitrack.service.ImageService;
import com.iitrack.service.Matcher;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.io.File;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

public final class ViewUtils {
    private ViewUtils() {}

    public static VBox page() {
        VBox page = new VBox(24);
        page.getStyleClass().add("page");
        page.setPadding(new Insets(34));
        return page;
    }

    public static Label title(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("page-title");
        return label;
    }

    public static Label eyebrow(String text) {
        Label label = new Label(text.toUpperCase());
        label.getStyleClass().add("eyebrow");
        return label;
    }

    public static Button button(String text, String style, Runnable action) {
        Button button = new Button(text);
        button.getStyleClass().addAll("action-button", style);
        button.setOnAction(event -> action.run());
        return button;
    }

    public static VBox itemCard(AppController app, Item item) {
        VBox card = new VBox(10);
        card.getStyleClass().add("item-card");
        card.setPrefWidth(260);
        card.getChildren().add(imageOrIcon(item, 250, 145));

        HBox heading = new HBox(8);
        Label name = new Label(item.getName());
        name.getStyleClass().add("card-title");
        name.setWrapText(true);
        HBox.setHgrow(name, Priority.ALWAYS);
        Label type = new Label(item.getType().toUpperCase());
        type.getStyleClass().addAll("tag", item.getType());
        heading.getChildren().addAll(name, type);
        card.getChildren().add(heading);

        boolean own = item.getOwnerId().equals(app.currentUser().getId());
        List<Matcher.Match> matches = own ? app.board().matchesFor(item) : List.of();
        if (!matches.isEmpty()) {
            Button badge = button("Possible Matches Found! (" + matches.size() + ")", "gold-badge", () -> app.showItem(item));
            card.getChildren().add(badge);
        }

        Label meta = new Label("#" + item.getRef() + " · " + item.place() + "\n" + item.getCategory() + " · "
                + item.getDate().format(DateTimeFormatter.ofPattern("MMM d, yyyy")) + "\n" + item.getStatus()
                + ("found".equals(item.getType()) ? " · Claim line: " + item.getClaims().size() : ""));
        meta.getStyleClass().add("muted");
        Label description = new Label(item.getDescription());
        description.setWrapText(true);
        description.setMaxHeight(44);
        card.getChildren().addAll(meta, description);

        HBox actions = new HBox(8, button("View details", "secondary", () -> app.showItem(item)));
        actions.setAlignment(Pos.CENTER_LEFT);
        if ("found".equals(item.getType()) && item.isOpen()) {
            if (own && !item.getClaims().isEmpty()) {
                actions.getChildren().add(button("Verify (" + item.getClaims().size() + ")", "primary", () -> app.showVerify(item)));
            } else if (!own) {
                int place = app.board().claimPosition(item, app.currentUser().getId());
                if (place >= 0) {
                    Button inLine = button(BoardService.ordinal(place + 1) + " in line", "secondary", () -> {});
                    inLine.setDisable(true);
                    actions.getChildren().add(inLine);
                } else {
                    actions.getChildren().add(button("Claim this", "primary", () -> app.claim(item)));
                }
            }
        }
        if ("found".equals(item.getType()) && own && item.isClaimed()) {
            actions.getChildren().add(button("Confirm handoff", "primary", () -> app.showVerify(item)));
        }
        card.getChildren().add(actions);
        return card;
    }

    /** The uploaded photo if there is one, otherwise the custom illustration for the category. */
    public static Node imageOrIcon(Item item, double width, double height) {
        File file = ImageService.resolve(item.getImagePath());
        if (file != null && file.exists()) {
            ImageView view = new ImageView(new Image(file.toURI().toString(), width * 2, height * 2, true, true));
            view.setFitWidth(width);
            view.setFitHeight(height);
            view.setPreserveRatio(true);
            view.setSmooth(true);
            VBox holder = new VBox(view);
            holder.setAlignment(Pos.CENTER);
            holder.setPrefSize(width, height);
            holder.getStyleClass().add("photo-holder");
            return holder;
        }
        return Illustrations.forCategory(item.getCategory(), width, height);
    }

    /** Proof of ownership: the claimant must answer the finder's secret question before joining the line. */
    public static Optional<String> askClaimAnswer(Item item) {
        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle("Prove it’s yours");
        dialog.setHeaderText(item.getVerifyQuestion());
        dialog.setContentText("Your answer:");
        javafx.scene.Node ok = dialog.getDialogPane().lookupButton(ButtonType.OK);
        ok.setDisable(true);
        dialog.getEditor().textProperty().addListener((o, oldValue, newValue) -> ok.setDisable(newValue.isBlank()));
        return dialog.showAndWait().map(String::trim).filter(text -> !text.isEmpty());
    }

    public static String timeAgo(LocalDateTime date) {
        long minutes = Math.max(0, Duration.between(date, LocalDateTime.now()).toMinutes());
        if (minutes < 1) return "just now";
        if (minutes < 60) return minutes + " min ago";
        long hours = minutes / 60;
        return hours < 24 ? hours + " hr ago" : hours / 24 + " d ago";
    }

    public static HBox sectionHeader(String title, Node action) {
        HBox header = new HBox(16);
        header.setAlignment(Pos.CENTER_LEFT);
        Label label = new Label(title);
        label.getStyleClass().add("section-title");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        header.getChildren().addAll(label, spacer);
        if (action != null) header.getChildren().add(action);
        return header;
    }

    public static void info(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(title);
        alert.setContentText(message);
        alert.showAndWait();
    }

    public static boolean confirm(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(title);
        alert.setHeaderText(title);
        alert.setContentText(message);
        return alert.showAndWait().filter(result -> result.getButtonData().isDefaultButton()).isPresent();
    }
}
