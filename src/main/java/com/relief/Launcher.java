package com.relief;

/**
 * Non-Application launcher entry point.
 * Allows running directly from IntelliJ IDEA / VS Code / Eclipse without JPMS module-info headaches.
 * You can also run via Maven: {@code mvn javafx:run}
 */
public final class Launcher {
    public static void main(String[] args) {
        MainApp.launchApp(args);
    }
}
