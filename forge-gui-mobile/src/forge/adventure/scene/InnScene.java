package forge.adventure.scene;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.scenes.scene2d.ui.Dialog;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.utils.Align;
import com.github.tommyettinger.textra.TextraButton;
import com.github.tommyettinger.textra.TextraLabel;
import forge.Forge;
import forge.adventure.data.AdventureEventData;
import forge.adventure.player.AdventurePlayer;
import forge.adventure.pointofintrest.PointOfInterestChanges;
import forge.adventure.stage.GameHUD;
import forge.adventure.util.AdventureEventController;
import forge.adventure.util.Controls;
import forge.adventure.util.Current;
import forge.adventure.util.KeyBinding;
import forge.model.CardBlock;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Scene for the Inn in towns
 */
public class InnScene extends UIScene {
    private static InnScene object;
    private static int localObjectId;
    private static String localPointOfInterestId;
    Scene lastGameScene;
    public static InnScene instance() {
        return instance(null, "", null, -1);
    }

    public static InnScene instance(Scene lastGameScene, String pointOfInterestId, PointOfInterestChanges localChanges, int objectId){
        if(object==null)
            object=new InnScene();

        changes = localChanges;
        localPointOfInterestId = pointOfInterestId;
        localObjectId = objectId;
        if (lastGameScene != null)
            object.lastGameScene=lastGameScene;
        return object;
    }


    TextraButton tempHitPointCost, sell, leave, event;
    Image healIcon, sellIcon, leaveIcon;
    private TextraLabel playerGold,playerShards,eventDescription;

    private InnScene() {

        super(Forge.isLandscapeMode() ? "ui/inn.json" : "ui/inn_portrait.json");
        tempHitPointCost = ui.findActor("tempHitPointCost");
        ui.onButtonPress("done", InnScene.this::done);
        ui.onButtonPress("tempHitPointCost", InnScene.this::potionOfFalseLife);
        ui.onButtonPress("sell", InnScene.this::sell);
        leave = ui.findActor("done");
        sell = ui.findActor("sell");
        playerGold = Controls.newAccountingLabel(ui.findActor("playerGold"), false);
        playerShards = Controls.newAccountingLabel(ui.findActor("playerShards"),true);

        leaveIcon = ui.findActor("leaveIcon");
        healIcon = ui.findActor("healIcon");
        sellIcon = ui.findActor("sellIcon");

        event = ui.findActor("event");
        eventDescription = ui.findActor("eventDescription");

        ui.onButtonPress("event", InnScene.this::chooseEvent);
    }



    public void done() {
        GameHUD.getInstance().getTouchpad().setVisible(false);
        Forge.switchScene(lastGameScene==null?GameScene.instance():lastGameScene);
    }

    public void potionOfFalseLife() {
        if (Current.player().potionOfFalseLife()){
            refreshStatus();
        }
    }

    @Override
    public void act(float delta) {
        stage.act(delta);
    }


    @Override
    public void render() {
        super.render();
    }

    private boolean eventCreationPending = false;
    int tempHealthCost = 0;
    static PointOfInterestChanges changes;

    @Override
    public void enter() {
        super.enter();
        refreshStatus();
        GameHUD.getInstance().updateBGM();
    }

    private void refreshStatus(){
        float townPriceModifier = changes == null ? 1f : changes.getTownPriceModifier();
        tempHealthCost = Math.round(Current.player().falseLifeCost() * townPriceModifier);
        boolean purchaseable = Current.player().getMaxLife() == Current.player().getLife() &&
                tempHealthCost <= Current.player().getGold();

        tempHitPointCost.setDisabled(!purchaseable);
        tempHitPointCost.setText("[+GoldCoin] " + tempHealthCost);

        List<Integer> openSlots = AdventureEventController.instance().getOpenSlots(localPointOfInterestId, localObjectId);
        if (openSlots.isEmpty()) {
            updateEventStatus();
        } else if (!eventCreationPending) {
            //New events have to be generated. Show the inn right away and fill the events in once they're ready.
            event.setDisabled(true);
            scheduleEventCreation(new ArrayDeque<>(openSlots));
        }
    }

    /** Creates the events one at a time, each after a frame that says how far it is, because generating one holds up the screen. */
    private void scheduleEventCreation(Deque<Integer> slots) {
        eventCreationPending = true;
        eventDescription.setText("[GREY]Loading events...");
        final String pointID = localPointOfInterestId;
        final int objectID = localObjectId;
        //Posted twice so at least one frame with the loading text is drawn before the blocking generation starts.
        Gdx.app.postRunnable(() -> Gdx.app.postRunnable(() -> {
            eventCreationPending = false;
            if (Forge.getCurrentScene() != this)
                return; //Left the inn in the meantime, the other events are created on the next visit.
            if (!pointID.equals(localPointOfInterestId) || objectID != localObjectId) {
                refreshStatus(); //Already in another inn
                return;
            }
            createLocalEvent(slots.poll());
            if (slots.isEmpty())
                updateEventStatus();
            else
                scheduleEventCreation(slots);
        }));
    }

    private void updateEventStatus() {
        List<AdventureEventData> events = localEvents();
        event.setDisabled(events.isEmpty());
        if (events.size() == 1) {
            event.setText("Info");
            eventDescription.setText(events.get(0).format + statusText(events.get(0)));
            return;
        }
        event.setText("Events");
        if (events.isEmpty()) {
            eventDescription.setText("[GREY]No events at this time");
            return;
        }
        long rewards = events.stream().filter(e -> e.eventStatus == AdventureEventController.EventStatus.Completed).count();
        long joined = events.stream().filter(e -> switch (e.eventStatus) {
            case Entered, Ready, Started -> true;
            default -> false;
        }).count();
        if (rewards > 0)
            eventDescription.setText(events.size() + " events, [GREEN]rewards available");
        else if (joined > 0)
            eventDescription.setText(events.size() + " events, [GREEN]" + joined + " joined");
        else
            eventDescription.setText(events.size() + " events available");
    }

    private static String statusText(AdventureEventData data) {
        return switch (data.eventStatus) {
            case Available -> " available";
            case Entered -> " [GREEN]entered";
            case Ready -> " [GREEN]ready";
            case Started -> " [GREEN]in progress";
            case Completed -> " [GREEN]rewards available";
            case Awarded -> " complete";
            case Abandoned -> " [RED]abandoned";
        };
    }

    private void sell() {
        ShopScene scene = ShopScene.instance(getUIBackground());
        scene.loadChanges(changes);
        Forge.switchScene(scene);
    }

    private static List<AdventureEventData> localEvents() {
        return AdventureEventController.instance().getEvents(localPointOfInterestId, localObjectId);
    }

    private static void createLocalEvent(int slot) {
        AdventureEventController controller = AdventureEventController.instance();
        AdventureEventData created = controller.createEvent(localPointOfInterestId, slot, localEvents());
        if (created == null)
            controller.leaveEmptyToday(localPointOfInterestId, slot);
        else
            controller.initializeEvent(created, localPointOfInterestId, localObjectId, slot, changes);
    }

    /** Puts the given event in the inn's first slot. */
    public static void replaceLocalEvent(AdventureEventController.EventFormat format, CardBlock cardBlock) {
        AdventureEventController controller = AdventureEventController.instance();
        AdventureEventData created = controller.createEvent(format, cardBlock, localPointOfInterestId);
        if (created == null)
            return;
        localEvents().stream().filter(data -> data.slot == 0).forEach(AdventurePlayer.current()::removeEvent);
        controller.initializeEvent(created, localPointOfInterestId, localObjectId, 0, changes);
    }

    /** Opens the inn's event, or lists them to choose from when there are several. */
    private void chooseEvent() {
        List<AdventureEventData> events = localEvents();
        if (events.isEmpty())
            return;
        if (events.size() == 1) {
            startEvent(events.get(0));
            return;
        }
        Dialog list = Controls.newDialog("");
        list.getContentTable().add(Controls.newTextraLabel("Choose an event")).padBottom(4).row();
        float width = Math.min(stage.getWidth() - 40, 300);
        for (AdventureEventData data : events) {
            TextraButton choice = Controls.newTextButton(describe(data), () -> {
                removeDialog();
                startEvent(data);
            });
            choice.getTextraLabel().setWrap(true);
            choice.getTextraLabel().setAlignment(Align.center);
            list.getContentTable().add(choice).width(width).height(46).padBottom(3).row();
        }
        list.button(Controls.newTextButton(Forge.getLocalizer().getMessage("lblBack"), this::removeDialog));
        showDialog(list);
    }

    /** Leaving the list returns to the inn, not to the town. */
    private boolean closeList() {
        if (dialogs.isEmpty())
            return false;
        removeDialog();
        return true;
    }

    @Override
    public boolean keyReleased(int keycode) {
        return KeyBinding.Back.isPressed(keycode) && closeList() || super.keyReleased(keycode);
    }

    @Override
    public boolean back() {
        return closeList() || super.back();
    }

    private static String describe(AdventureEventData data) {
        //A Jumpstart block is named "Jumpstart 2025", or after its set and then Jumpstart. Either way the word is said once
        String set = data.getCardBlock() == null ? data.cardBlockName : data.getCardBlock().getName();
        String name = set.startsWith(data.format.toString()) ? set : data.format + ": " + set.replaceFirst(" Jumpstart$", "");
        if (data.eventStatus != AdventureEventController.EventStatus.Available)
            return name + "\n" + statusText(data).trim();
        float townPriceModifier = changes == null ? 1f : changes.getTownPriceModifier();
        return name + "\n" + Math.round(data.eventRules.goldToEnter * townPriceModifier) + " [+Gold]  or  "
                + Math.round(data.eventRules.shardsToEnter * townPriceModifier) + " [+Shards]";
    }

    private void startEvent(AdventureEventData data) {
        Forge.switchScene(EventScene.instance(this, data, changes), true);
    }

}
