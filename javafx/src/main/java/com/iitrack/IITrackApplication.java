package com.iitrack;

import com.iitrack.ui.AppController;
import javafx.application.Application;
import javafx.stage.Stage;

public class IITrackApplication extends Application {
    @Override
    public void start(Stage stage) {
        new AppController(stage).showLanding();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
