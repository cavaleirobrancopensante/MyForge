package forge.app;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.scenes.scene2d.*;

import com.github.tommyettinger.textra.*;
import forge.Forge;
import forge.adventure.data.*;
import forge.adventure.player.AdventurePlayer;
import forge.adventure.pointofintrest.*;
import forge.adventure.scene.*;
import forge.adventure.util.*;
import forge.adventure.world.WorldSave;
import forge.card.ColorSet;
import forge.item.PaperCard;
import forge.model.FModel;
import java.util.*;
import java.util.List;
import java.util.concurrent.*;

public class TavernTest {
    static <T> T ui(Callable<T> c) throws Exception {
        CompletableFuture<T> f = new CompletableFuture<>();
        Gdx.app.postRunnable(() -> { try { f.complete(c.call()); } catch (Throwable t) { f.completeExceptionally(t); } });
        return f.get(240, TimeUnit.SECONDS);
    }
    static void shot(String n) throws Exception {
        Thread.sleep(1500);
        ui(() -> { Pixmap p = Pixmap.createFromFrameBuffer(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
            PixmapIO.writePNG(Gdx.files.absolute(System.getProperty("shots") + "/" + n + ".png"), p, 6, true); p.dispose(); return 0; });
    }
    static List<AdventureEventData> ev(String id) { return AdventureEventController.instance().getEvents(id, 1); }
    static String show(List<AdventureEventData> l) { StringBuilder b = new StringBuilder(); for (AdventureEventData e : l) b.append("[").append(e.slot).append(" ").append(e.format).append("/").append(e.getCardBlock()).append("/").append(e.eventStatus).append("] "); return b.toString(); }
    static Actor find(Group g, String text) { Actor last = null; for (Actor a : g.getChildren()) { if (a instanceof TextraButton t && t.getText() != null && t.getText().contains(text)) last = a; else if (a instanceof Group h) { Actor r = find(h, text); if (r != null) last = r; } } return last; }
    static void click(String text) throws Exception { ui(() -> { Actor a = find(((UIScene) Forge.getCurrentScene()).getUI().getStage().getRoot(), text); if (a == null) throw new Exception("no button " + text); 
        InputEvent d = new InputEvent(); d.setType(InputEvent.Type.touchDown); d.setButton(0); d.setPointer(0); a.fire(d); InputEvent u = new InputEvent(); u.setType(InputEvent.Type.touchUp); u.setButton(0); u.setPointer(0); a.fire(u); return 0; }); }
    static void enter(PointOfInterest p) throws Exception { ui(() -> { Forge.switchScene(InnScene.instance(null, p.getID(), WorldSave.getCurrentSave().getPointOfInterestChanges(p.getID()), 1)); return 0; }); }
    static void filled(String id, int n) throws Exception { for (int i = 0; i < 600; i++) { if (ui(() -> ev(id).size()) >= n) return; Thread.sleep(100); } throw new Exception("only " + show(ev(id))); }
    static void must(boolean b, String m) throws Exception { if (!b) throw new Exception("FAILED " + m); System.out.println("TT ok " + m); }

    public static void main(String[] args) {
        Forge.createNewAdventureMap = true;
        new Thread(() -> {
            try { run(args); System.out.println("TT ALL OK"); Runtime.getRuntime().halt(0); }
            catch (Throwable t) { System.out.println("TT " + t); t.printStackTrace(System.out); try { shot("error"); } catch (Throwable x) { } Runtime.getRuntime().halt(1); }
        }).start();
        Main.main(args);
    }
    static void run(String[] args) throws Exception {
        String tag = System.getProperty("tag");
        for (int i = 0; i < 300 && !(Forge.safeToClose && Forge.getCurrentScene() != null); i++) Thread.sleep(1000);
        Thread.sleep(3000);
        System.out.println("TT scene " + Forge.getCurrentScene() + " plane " + Config.instance().getSettingData().plane);
        ui(() -> { Forge.createNewAdventureMap = false; var c = Config.instance().getConfigData();
            var ed = c.starterEditions == null ? null : FModel.getMagicDb().getEditions().get(c.starterEditions[0]);
            WorldSave.generateNewWorld("Tester", true, 0, 0, ColorSet.fromNames("white".toCharArray()), c.difficulties[0], AdventureModes.Standard, 0, ed, 1234); return 0; });
        List<PointOfInterest> towns = new ArrayList<>();
        for (PointOfInterest p : WorldSave.getCurrentSave().getWorld().getAllPointOfInterest()) if ("town".equals(p.getData().type) || "capital".equals(p.getData().type)) towns.add(p);
        System.out.println("TT towns " + towns.size());
        PointOfInterest a = towns.get(0);
        int want = Integer.getInteger("want", 3);
        long t0 = System.currentTimeMillis(); enter(a); filled(a.getID(), want);
        System.out.println("TT first inn took " + (System.currentTimeMillis() - t0) + " ms: " + show(ev(a.getID())));
        shot(tag + "-inn"); click("Events"); shot(tag + "-list");
        click(ev(a.getID()).get(1).eventRules.goldToEnter + " "); Thread.sleep(3000); shot(tag + "-event");
        must(Forge.getCurrentScene() instanceof EventScene, "the list opens the event");
        AdventureEventData second = ev(a.getID()).get(1);
        ui(() -> { second.eventStatus = AdventureEventController.EventStatus.Ready; Forge.switchScene(InnScene.instance(null, a.getID(), null, 1)); return 0; });
        shot(tag + "-joined-inn"); click("Events"); shot(tag + "-joined-list"); click("Back"); Thread.sleep(700);
        must(Forge.getCurrentScene() instanceof InnScene && ((UIScene) Forge.getCurrentScene()).dialogs.isEmpty(), "the Back button closes only the list");
        click("Events"); Thread.sleep(700); must(((UIScene) Forge.getCurrentScene()).dialogs.size == 1, "the list opens again");
        ui(() -> { UIScene s = (UIScene) Forge.getCurrentScene(); s.keyPressed(com.badlogic.gdx.Input.Keys.ESCAPE); s.keyReleased(com.badlogic.gdx.Input.Keys.ESCAPE); return 0; }); Thread.sleep(700);
        must(Forge.getCurrentScene() instanceof InnScene && ((UIScene) Forge.getCurrentScene()).dialogs.isEmpty(), "Esc closes only the list");
        ui(() -> { second.eventStatus = AdventureEventController.EventStatus.Available; AdventureEventController.instance().finalizeEvent(second); return 0; });
        enter(a); Thread.sleep(3000);
        System.out.println("TT after one is done " + show(ev(a.getID())));
        must(ev(a.getID()).size() == want - 1, "a finished event does not come back the same day, and the others stay");
        String before = show(ev(a.getID()));
        ui(() -> { if (!WorldSave.getCurrentSave().save("t", 5) || !WorldSave.load(5)) throw new Exception("save"); return 0; });
        must(show(ev(a.getID())).equals(before), "events survive a save and a load");
        if (want < 3) return;
        for (boolean veteran : new boolean[]{false, true}) {
            if (veteran) ui(() -> { for (int i = 0; i < 12; i++) AdventurePlayer.current().getStatistic().setResult("Goblin", true); return 0; });
            Map<String, Integer> f = new TreeMap<>(), sets = new TreeMap<>(); int mixed = 0, n = 0; long most = 0;
            for (int i = 1 + (veteran ? 25 : 0); i < 26 + (veteran ? 25 : 0); i++) {
                PointOfInterest p = towns.get(i); long t = System.currentTimeMillis(); enter(p); filled(p.getID(), 3); most = Math.max(most, System.currentTimeMillis() - t);
                Set<String> blocks = new HashSet<>(), kinds = new HashSet<>();
                for (AdventureEventData e : ev(p.getID())) { f.merge(e.format.name(), 1, Integer::sum); String s = e.getCardBlock().getName().replace(" Jumpstart", ""); sets.merge(s, 1, Integer::sum); blocks.add(s); kinds.add(e.format.name()); }
                if (blocks.size() != 3) throw new Exception("FAILED same set twice " + show(ev(p.getID())));
                if (kinds.size() > 1) mixed++; n++;
            }
            System.out.println("TT " + (veteran ? "10+ wins" : "new player") + " " + n + " inns, mixed " + mixed + ", " + f + ", slowest " + most + " ms, sets " + sets);
        }
        final AdventureEventData old = ev(a.getID()).get(0);
        int shards = ui(() -> { AdventurePlayer.current().addShards(100); Config.instance().getConfigData().eventRerollPrice = 10; Forge.switchScene(EventScene.instance(InnScene.instance(null, a.getID(), null, 1), old, null)); return AdventurePlayer.current().getShards(); });
        Thread.sleep(2000); click("[+Refresh]"); Thread.sleep(4000);
        System.out.println("TT reroll " + show(ev(a.getID())));
        must(!ev(a.getID()).contains(old) && ev(a.getID()).stream().anyMatch(e -> e.slot == old.slot) && AdventurePlayer.current().getShards() == shards - 10, "a reroll replaces only its own event");
        ui(() -> { Forge.switchScene(MapViewScene.instance()); return 0; }); Thread.sleep(3000); ui(() -> { MapViewScene.instance().details(); return 0; }); shot(tag + "-map");
    }
}
