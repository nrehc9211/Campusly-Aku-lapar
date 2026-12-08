package app;

import console.Console;
import console.WelcomeMenu;
import java.awt.Desktop;
import java.io.File;
import java.net.URI;

/**
 * Program entry point. Run it from the project folder (the one with data/ and web/ inside).
 * It loads every txt file, starts the Java web server and opens the browser.
 * The same program also has a text menu (Scanner) in this window; both use the same data.
 */
public class Main {
    /** Loads the data, starts the website and then the text menu. */
    public static void main(String[] args) throws Exception {
        if (!new File("web/index.html").exists()) {
            System.out.println("Please run Campusly from the project folder (where data/ and web/ are).");
            return;
        }
        ServiceHub hub = new ServiceHub();
        int port = hub.config.getInt("PORT", 8080);
        new HttpApiServer(hub).start(port);
        String url = "http://localhost:" + port;
        System.out.println("Campusly is running at " + url);
        System.out.println("Data folder: " + new File("data").getAbsolutePath());
        System.out.println(hub.ai.isConfigured() ? "AI: " + hub.ai.getProvider() + " key found (config.txt or environment variable)"
                                                  : "AI: no key in config.txt - AI features use the Java fallback");
        System.out.println("Use the website, or the text menu below. Press Ctrl+C to stop.");
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(new URI(url));
            }
        } catch (Exception e) {
            System.out.println("Open " + url + " in your browser.");
        }
        try {
            new WelcomeMenu(hub, new Console(hub.lock)).run();
            System.exit(0);                        // "Stop Campusly" was chosen
        } catch (IllegalStateException e) {
            System.out.println("No keyboard here: only the website is running.");   // started in the background
        }
    }
}
