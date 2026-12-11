package com.iitrack.ui;

import com.iitrack.model.User;
import com.iitrack.service.AuthService;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.util.UUID;

public final class AuthViews {
    private AuthViews() {}

    public static Node landing(AppController app) {
        BorderPane root = new BorderPane();
        root.getStyleClass().add("landing");

        Label brand = new Label("IITrack.");
        brand.getStyleClass().add("landing-brand");
        BorderPane.setMargin(brand, new Insets(24, 36, 24, 36));
        root.setTop(brand);

        VBox copy = new VBox(18);
        copy.setMaxWidth(620);
        copy.getChildren().addAll(
                ViewUtils.eyebrow("Made for the MSU-IIT community"),
                heading("Lost it?\nTrack it."),
                paragraph("One campus board for lost and found items. Post what went missing, spot a match, and help it find its way home.")
        );
        HBox actions = new HBox(14,
                ViewUtils.button("Create an account", "primary", app::showSignUp),
                ViewUtils.button("I already have an account", "secondary", app::showSignIn));
        copy.getChildren().add(actions);

        VBox board = new VBox(20);
        board.getStyleClass().add("notice-board");
        board.setAlignment(Pos.CENTER);
        board.getChildren().addAll(note("LOST", "Student ID", "Last seen near the library"),
                note("FOUND", "Room keys", "Found outside the CED building"));

        HBox content = new HBox(70, copy, board);
        content.setAlignment(Pos.CENTER);
        content.setPadding(new Insets(30, 70, 70, 70));
        root.setCenter(content);
        return root;
    }

    public static Node signIn(AppController app) {
        TextField email = new TextField();
        email.setPromptText("Campus email");
        PasswordField password = new PasswordField();
        password.setPromptText("Password");
        Label error = errorLabel();

        VBox card = authCard("Follow the clue", "Your campus board missed you.");
        Button submit = ViewUtils.button("Sign in", "primary", () -> {
            User user = app.store().data().getUsers().stream()
                    .filter(candidate -> candidate.getEmail().equalsIgnoreCase(email.getText().trim()))
                    .findFirst().orElse(null);
            if (user == null || !AuthService.passwordMatches(user, password.getText())) {
                error.setText("No match. Check your campus email and password.");
                return;
            }
            app.setCurrentUser(user);
            app.showHome();
        });
        card.getChildren().addAll(email, password, error, submit,
                ViewUtils.button("Create an account", "link", app::showSignUp),
                ViewUtils.button("Back", "link", app::showLanding));
        return centered(card);
    }

    public static Node signUp(AppController app) {
        TextField name = new TextField();
        name.setPromptText("Your name");
        TextField email = new TextField();
        email.setPromptText("Campus email");
        PasswordField password = new PasswordField();
        password.setPromptText("Password");
        PasswordField confirm = new PasswordField();
        confirm.setPromptText("Confirm password");
        Label error = errorLabel();

        VBox card = authCard("Join the hunt", "Only @g.msuiit.edu.ph accounts can join.");
        Button submit = ViewUtils.button("Create account", "primary", () -> {
            String normalizedEmail = email.getText().trim().toLowerCase();
            if (name.getText().isBlank()) {
                error.setText("Tell us what to call you.");
            } else if (!normalizedEmail.endsWith("@g.msuiit.edu.ph")) {
                error.setText("Use your MSU-IIT campus email.");
            } else if (!AuthService.validPassword(password.getText())) {
                error.setText("Use 8+ characters with a letter and number.");
            } else if (!password.getText().equals(confirm.getText())) {
                error.setText("The passwords do not match.");
            } else if (app.store().data().getUsers().stream()
                    .anyMatch(user -> user.getEmail().equals(normalizedEmail))) {
                error.setText("That account already exists.");
            } else {
                User user = AuthService.createUser("user-" + UUID.randomUUID(), name.getText().trim(),
                        normalizedEmail, password.getText(), LocalDate.now());
                app.store().data().getUsers().add(user);
                app.store().save();
                app.setCurrentUser(user);
                app.showHome();
            }
        });
        card.getChildren().addAll(name, email, password, confirm, error, submit,
                ViewUtils.button("Already have an account", "link", app::showSignIn),
                ViewUtils.button("Back", "link", app::showLanding));
        return centered(card);
    }

    private static BorderPane centered(Node content) {
        BorderPane root = new BorderPane(content);
        root.getStyleClass().add("auth-background");
        return root;
    }

    private static VBox authCard(String title, String description) {
        VBox card = new VBox(14);
        card.setMaxWidth(470);
        card.setPadding(new Insets(36));
        card.setAlignment(Pos.CENTER);
        card.getStyleClass().add("auth-card");
        Label brand = new Label("IITrack.");
        brand.getStyleClass().add("landing-brand");
        card.getChildren().addAll(brand, ViewUtils.title(title), paragraph(description));
        return card;
    }

    private static Label heading(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("hero-title");
        return label;
    }

    private static Label paragraph(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.getStyleClass().add("body-copy");
        return label;
    }

    private static VBox note(String type, String title, String description) {
        VBox note = new VBox(7, ViewUtils.eyebrow(type), new Label(title), new Label(description));
        note.getStyleClass().add("board-note");
        ((Label) note.getChildren().get(1)).getStyleClass().add("section-title");
        return note;
    }

    private static Label errorLabel() {
        Label error = new Label();
        error.getStyleClass().add("error");
        error.setWrapText(true);
        return error;
    }
}
