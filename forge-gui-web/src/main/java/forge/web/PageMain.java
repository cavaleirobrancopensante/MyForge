package forge.web;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import forge.gui.GuiBase;
import forge.localinstance.properties.ForgeConstants;
import forge.localinstance.properties.ForgeNetPreferences.FNetPref;
import forge.model.FModel;
import forge.util.IHasForgeLog;
import forge.web.images.WebImageFetcher;
import forge.web.protocol.BrowserChannel;
import forge.web.protocol.MessageJson;

import java.io.File;
import java.util.Base64;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Forge inside the browser's own page, with no server: a Java runtime made for browsers runs this in the background of the page.
 * The page's messages and its requests for files come through the native methods, which play/pages/engine.js provides.
 */
public final class PageMain implements IHasForgeLog {
    private static final int OK = 200;
    private static final int REFUSED = 400;
    private static final int FAILED = 500;

    private PageMain() {
    }

    /** Waits for the page's next message, as JSON. Its kind says which: open, text, close, get or restore. */
    private static native String next();

    /** Sends one of the game's messages to the page, or null to close the page's connection. */
    private static native void send(String message);

    private static native void reply(int request, int status, String type, byte[] body);

    /** Downloads a file from another site. Returns null when it is not there or the site does not let pages read it. */
    private static native byte[] download(String url);

    /** Tells the page how far the start is. */
    private static native void progress(String step, int count);

    /** args: the data's zip, the folder to keep it in, and the data's version. */
    public static void main(final String[] args) throws Exception {
        final File home = new File(args[1]);
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            System.out.println("[ERROR] " + t.getName() + " ended by " + e);
            e.printStackTrace(System.out);
        });
        progress("data", 0);
        PageData.prepare(new File(args[0]), home, args[2], n -> progress("data", n));
        progress("cards", 0);
        WebImageFetcher.setSource(PageMain::download);
        final WebGuiBase ui = new WebGuiBase();
        GuiBase.setInterface(ui);
        FModel.initialize(null, prefs -> null, false);
        FModel.getNetPreferences().setPref(FNetPref.UPnP, "NEVER");
        final WebHub hub = new WebHub(ui, Integer.MAX_VALUE, () -> { });
        final WebServer files = new WebServer(hub);
        hub.setServer(files);
        hub.quitWhenEmpty(false);
        files.onEveryBrowser = message -> send(MessageJson.WRITER.toJson(MessageJson.encode(message)));
        final ExecutorService work = Executors.newFixedThreadPool(4);
        progress("ready", 0);
        BrowserChannel page = null;
        while (true) {
            final JsonObject m = JsonParser.parseString(next()).getAsJsonObject();
            try {
                switch (m.get("kind").getAsString()) {
                    case "open" -> {
                        page = new Page();
                        hub.connected(page, "page", true);
                    }
                    case "text" -> {
                        if (page != null) {
                            hub.onMessage(page, JsonParser.parseString(m.get("text").getAsString()).getAsJsonObject());
                        }
                    }
                    default -> work.execute(() -> answer(files, m));
                }
            } catch (final RuntimeException e) {
                netLog.warn(e, "Bad message from the page");
            }
        }
    }

    private static final class Page implements BrowserChannel {
        @Override
        public void send(final JsonObject message) {
            PageMain.send(MessageJson.WRITER.toJson(message));
        }

        @Override
        public void close() {
            PageMain.send(null);
        }
    }

    private static void answer(final WebServer files, final JsonObject m) {
        final int id = m.get("id").getAsInt();
        final File user = new File(ForgeConstants.USER_DIR);
        try {
            switch (m.get("kind").getAsString()) {
                case "backup" -> reply(id, OK, "application/zip", PageData.backup(user));
                case "restore" -> reply(id, PageData.restore(Base64.getDecoder().decode(m.get("data").getAsString()), user) ? OK : REFUSED, "text/plain", new byte[0]);
                default -> {
                    final WebServer.Reply r = files.answer(m.get("uri").getAsString());
                    reply(id, r.status(), r.type(), r.body());
                }
            }
        } catch (final Exception e) {
            netLog.warn(e, "Could not answer the page");
            reply(id, FAILED, "text/plain", new byte[0]);
        }
    }
}
