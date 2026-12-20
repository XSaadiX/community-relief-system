package com.relief;

import com.relief.facade.ReliefCoordinatorFacade;
import com.relief.ui.AppShell;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.text.Font;
import javafx.stage.Stage;

import java.io.InputStream;
import java.net.URL;

/**
 * JavaFX entry point: loads the font and theme, then shows the app shell (sidebar + pages).
 * All screens share one {@link ReliefCoordinatorFacade}.
 */
public class MainApp extends Application {
    private final ReliefCoordinatorFacade facade = new ReliefCoordinatorFacade();
    private AppShell shell;

    public static void launchApp(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage primaryStage) {
        loadFonts();
        shell = new AppShell(facade);

        Scene scene = new Scene(shell, 1320, 820);
        URL cssUrl = getClass().getResource("/styles/app.css");
        if (cssUrl != null) {
            scene.getStylesheets().add(cssUrl.toExternalForm());
        }

        primaryStage.setTitle("ReliefHub — Community aid coordination");
        for (int size : new int[]{16, 32, 48, 64, 128, 256}) {
            InputStream icon = getClass().getResourceAsStream("/icons/app-" + size + ".png");
            if (icon != null) {
                primaryStage.getIcons().add(new Image(icon));
            }
        }
        primaryStage.setMinWidth(1100);
        primaryStage.setMinHeight(680);
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    public AppShell getShell() {
        return shell;
    }

    private void loadFonts() {
        for (String weight : new String[]{"Regular", "Medium", "SemiBold", "Bold"}) {
            try (InputStream in = getClass().getResourceAsStream("/fonts/Inter-" + weight + ".otf")) {
                if (in != null) {
                    Font.loadFont(in, 13);
                }
            } catch (Exception ignored) {
                // The theme falls back to the system font.
            }
        }
    }
}
