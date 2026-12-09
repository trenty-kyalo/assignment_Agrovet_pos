package com.ndagani.pos.view;

import javafx.application.Application;

/**
 * Classpath-friendly launcher for {@link PosApp} so the JavaFX POS can be started directly
 * from an IDE or {@code java -cp ...} without requiring explicit {@code --module-path} flags.
 */
public final class PosLauncher {

    private PosLauncher() {
    }

    public static void main(String[] args) {
        Application.launch(PosApp.class, args);
    }
}
