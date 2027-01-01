package forge.web.browser;

import forge.gui.GuiBase;
import forge.localinstance.properties.ForgePreferences.FPref;
import forge.model.FModel;
import forge.web.WebGuiBase;

import java.io.File;
import java.io.FileInputStream;

/** Times each step of starting the game in a page. */
public final class BrowserProbe {
    private static long last = System.currentTimeMillis();

    private BrowserProbe() {
    }

    private static void step(final String what) {
        final long now = System.currentTimeMillis();
        final Runtime r = Runtime.getRuntime();
        System.out.println("PROBE " + what + ": " + (now - last) + " ms, memory " + ((r.totalMemory() - r.freeMemory()) >> 20) + "/" + (r.maxMemory() >> 20) + " MB");
        last = now;
    }

    public static void main(final String[] args) throws Exception {
        try {
            System.out.println("PROBE java " + System.getProperty("java.version") + " cpus " + Runtime.getRuntime().availableProcessors() + " dir " + new File("").getAbsolutePath());
            final File home = new File(args[1]);
            if (!new File(home, "res").exists()) {
                System.out.println("PROBE files " + PageData.unpack(new FileInputStream(args[0]), home));
                step("unpack");
            }
            GuiBase.setInterface(new WebGuiBase());
            step("gui, assets " + GuiBase.getInterface().getAssetsDir());
            final boolean lazy = Boolean.parseBoolean(args[2]);
            FModel.initialize(null, prefs -> {
                prefs.setPref(FPref.LOAD_CARD_SCRIPTS_LAZILY, lazy);
                return null;
            }, false);
            step("model");
            System.out.println("PROBE cards " + FModel.getMagicDb().getCommonCards().getUniqueCards().size());
            step("count");
            System.out.println("PROBE DONE");
        } catch (final Throwable e) {
            e.printStackTrace(System.out);
            System.out.println("PROBE FAILED " + e);
        }
    }
}
