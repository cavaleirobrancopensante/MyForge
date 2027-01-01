package forge.adventure.util;

import forge.StaticData;
import forge.adventure.data.AdventureEventData;
import forge.adventure.player.AdventurePlayer;
import forge.adventure.pointofintrest.PointOfInterestChanges;
import forge.deck.Deck;
import forge.deck.DeckFormat;
import forge.item.BoosterPack;
import forge.item.PaperCard;
import forge.item.SealedTemplate;
import forge.item.generation.UnOpenedProduct;
import forge.model.CardBlock;
import forge.model.FModel;
import forge.util.Aggregates;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Predicate;
import java.util.function.Supplier;

public class AdventureEventController implements Serializable {
    public void finalizeEvent(AdventureEventData completedEvent) {
        Current.player().getStatistic().setResult(completedEvent);
        Current.player().removeEvent(completedEvent);
    }

    public enum EventFormat {
        Draft,
        Sealed,
        Jumpstart,
        Constructed;

        public static EventFormat smartValueOf(String name) {
            return Arrays.stream(EventFormat.values())
                    .filter(e -> e.name().equalsIgnoreCase(name))
                    .findFirst().orElse(null);
        }

        @Override
        public String toString() {
            return switch (this) {
                case Sealed -> "Sealed Deck";
                case Jumpstart -> "Jumpstart";
                case Draft -> "Draft";
                case Constructed -> "Constructed";
                default -> name();
            };
        }

        public DeckFormat getDeckFormat() {
            return DeckFormat.Limited;
        }
    }

    public enum EventStyle {
        Bracket,
        RoundRobin,
        Swiss
    }

    public enum EventStatus {
        Available, // New event
        Entered,   // Entry fee paid, deck not locked in
        Ready,     // Deck is registered but can still be edited
        Started,   // Matches available
        Completed, // All matches complete, rewards pending
        Awarded,   // Rewards distributed
        Abandoned  // Ended without completing all matches
    }

    private static AdventureEventController object;

    public static AdventureEventController instance() {
        if (object == null) {
            object = new AdventureEventController();
        }
        return object;
    }

    private AdventureEventController() {

    }

    private final Map<String, Long> nextEventDate = new HashMap<>();

    public static void clear() {
        object = null;
    }

    /** A kind of event an inn could offer, before the slow part of building it. */
    private record Offer(EventFormat format, CardBlock block) {
        private static Offer of(AdventureEventData event) {
            return new Offer(event.format, event.getCardBlock());
        }

        /** The set an offer is about. A set's Jumpstart block holds no sets of its own, only the set its lands come from. */
        private String theme() {
            return block.getSets().isEmpty() ? block.getLandSet().getCode() : block.getSets().get(0).getCode();
        }
    }

    public int getEventsPerInn() {
        return Math.max(1, Config.instance().getConfigData().eventsPerInn);
    }

    /** The events the inn holds, in the order of their slots. */
    public List<AdventureEventData> getEvents(String pointID, int eventOrigin) {
        List<AdventureEventData> events = new ArrayList<>();
        for (AdventureEventData data : AdventurePlayer.current().getEvents()) {
            if (data.sourceID.equals(pointID) && data.eventOrigin == eventOrigin)
                events.add(data);
        }
        events.sort(Comparator.comparingInt(data -> data.slot));
        return events;
    }

    /** The inn's slots that hold no event and may get a new one today. A cheap check, which generates nothing. */
    public List<Integer> getOpenSlots(String pointID, int eventOrigin) {
        Set<Integer> taken = new HashSet<>();
        for (AdventureEventData data : getEvents(pointID, eventOrigin))
            taken.add(data.slot);
        List<Integer> open = new ArrayList<>();
        for (int slot = 0; slot < getEventsPerInn(); slot++) {
            if (!taken.contains(slot) && !isEventOnCooldown(pointID, slot))
                open.add(slot);
        }
        return open;
    }

    private static String cooldownKey(String pointID, int slot) {
        return pointID + "#" + slot;
    }

    private boolean isEventOnCooldown(String pointID, int slot) {
        Long next = nextEventDate.get(cooldownKey(pointID, slot));
        return next != null && next >= LocalDate.now().toEpochDay();
    }

    /** For a slot with nothing new to offer. Otherwise it would fill as soon as another event is finished, which would then return the same day. */
    public void leaveEmptyToday(String pointID, int slot) {
        nextEventDate.put(cooldownKey(pointID, slot), LocalDate.now().toEpochDay());
    }

    /** Builds an event for one of the inn's slots, unlike the ones it already holds, or null if there is nothing new to offer. */
    public AdventureEventData createEvent(String pointID, int slot, List<AdventureEventData> others) {
        return createEvent(getEventSeed(pointID, LocalDate.now().toEpochDay(), slot), others);
    }

    public AdventureEventData createEvent(long eventSeed, List<AdventureEventData> others) {
        Random random = new Random(eventSeed);
        // After a certain number of wins, stop offering Jumpstart events
        boolean beginner = Current.player().getStatistic().totalWins() < 10;
        Set<EventFormat> formats = EnumSet.noneOf(EventFormat.class);
        Set<String> themes = new HashSet<>();
        Set<Offer> held = new HashSet<>();
        for (AdventureEventData data : others) {
            formats.add(data.format);
            if (data.getCardBlock() == null)
                continue; //its set is not in the game any more
            themes.add(Offer.of(data).theme());
            held.add(Offer.of(data));
        }

        Offer offer = pickVaried(() -> {
            EventFormat format = rollFormat(random, beginner);
            CardBlock block = AdventureEventData.pickCardBlockByFormat(format);
            //No block covers cases where a realm has no edition that matches the event style
            return block == null ? null : new Offer(format, block);
        }, o -> !themes.contains(o.theme()) && !formats.contains(o.format()), o -> !themes.contains(o.theme()), o -> !held.contains(o));
        return offer == null ? null : new AdventureEventData(eventSeed, offer.format(), offer.block());
    }

    static EventFormat rollFormat(Random random, boolean beginner) {
        if (beginner && random.nextInt(10) <= 2)
            return EventFormat.Jumpstart;
        // Experimental: 1 out of 4 chance for it to be a Sealed Deck event
        return random.nextInt(4) == 3 ? EventFormat.Sealed : EventFormat.Draft;
    }

    /**
     * Rolls a few times for a candidate that passes the first wish, then for one that passes the next, and so on.
     * A wish that cannot be met here, such as a second set in a realm of one set, costs little. The last wish gets many rolls, because
     * it may be down to one unlikely format.
     * Returns null if no roll met even the last wish.
     */
    @SafeVarargs
    static <T> T pickVaried(Supplier<T> roll, Predicate<T>... wishes) {
        for (int w = 0; w < wishes.length; w++) {
            Predicate<T> wish = wishes[w];
            for (int i = 0; i < (w == wishes.length - 1 ? 60 : 6); i++) {
                T candidate = roll.get();
                if (candidate != null && wish.test(candidate))
                    return candidate;
            }
        }
        return null;
    }

    public AdventureEventData createEvent(EventFormat format, CardBlock cardBlock, String pointID) {
        long eventSeed = getEventSeed(pointID, LocalDate.now().toEpochDay(), 0);
        AdventureEventData e = new AdventureEventData(eventSeed, format, cardBlock);
        if(e.cardBlock == null)
             return null;
        return e;
    }

    /**
     * The same inn rolls the same kinds of events all day. Every bit of the result depends on the inn, the day and the slot, because
     * Random answers alike for seeds that are close together, which once left a town with one format for months.
     */
    static long getEventSeed(String pointID, long day, int slot) {
        long seed = 0xcbf29ce484222325L;
        for (int i = 0; i < pointID.length(); i++)
            seed = (seed ^ pointID.charAt(i)) * 0x100000001b3L;
        seed = mix(mix(seed ^ day) + slot);
        return seed & Long.MAX_VALUE;
    }

    /** The finisher of MurmurHash3, which spreads a change of one bit over all 64. */
    private static long mix(long z) {
        z = (z ^ (z >>> 33)) * 0xff51afd7ed558ccdL;
        z = (z ^ (z >>> 33)) * 0xc4ceb9fe1a85ec53L;
        return z ^ (z >>> 33);
    }

    public void initializeEvent(AdventureEventData e, String pointID, int eventOrigin, int slot, PointOfInterestChanges changes) {
        e.sourceID = pointID;
        e.eventOrigin = eventOrigin;
        e.slot = slot;

        AdventureEventData.PairingStyle pairingStyle = switch (e.style) {
            case RoundRobin -> AdventureEventData.PairingStyle.RoundRobin;
            case Swiss -> AdventureEventData.PairingStyle.Swiss;
            case Bracket -> AdventureEventData.PairingStyle.SingleElimination;
        };

        e.eventRules = new AdventureEventData.AdventureEventRules(e.format, pairingStyle, changes == null ? 1f : changes.getTownPriceModifier());

        e.generateParticipants();

        AdventurePlayer.current().addEvent(e);
        nextEventDate.put(cooldownKey(pointID, slot), LocalDate.now().toEpochDay() + new Random().nextInt(2)); //next availability date for this slot
    }

    public Deck generateBooster(String setCode) {
        SealedTemplate template = AdventureOverrides.instance().getBoosterTemplate(setCode);
        List<PaperCard> cards = CardUtil.generateRestrictedAwareBoosterPack(template);
        Deck output = new Deck();
        output.getMain().add(cards);
        String editionName = FModel.getMagicDb().getEditions().get(setCode).getName();
        output.setName(editionName + " Booster");
        output.setComment(setCode);
        return output;
    }
    public Deck generateBoosterByColor(String color) {
        List<PaperCard> cards = CardUtil.generateRestrictedAwareBoosterPack(
                BoosterPack.fromColor(color).getSealedTemplate());
        Deck output = new Deck();
        output.getMain().add(cards);
        String editionName = color + " Booster Pack";
        output.setName(editionName);
        output.setComment(color);
        return output;
    }

    public List<Deck> getJumpstartBoosters(CardBlock block, int count) {
        // Get all candidates, then remove at random until no more than count are included
        // This will prevent duplicate choices within a round of a Jumpstart draft
        List<Deck> packsAsDecks = new ArrayList<>();
        for (SealedTemplate template : StaticData.instance().getSpecialBoosters()) {
            if (!template.getEdition().contains(block.getLandSet().getCode()))
                continue;
            UnOpenedProduct toOpen = CardUtil.createRestrictedAwareBooster(template);

            Deck contents = new Deck();
            contents.getMain().add(toOpen.get());

            int size = contents.getMain().toFlatList().size();

            if (size < 18 || size > 25)
                continue;

            contents.setName(template.getEdition());

            int black = 0;
            int blue = 0;
            int green = 0;
            int red = 0;
            int white = 0;
            int multi = 0;
            int colorless = 0;

            for (PaperCard card : contents.getMain().toFlatList()) {
                int colors = 0;
                if (card.getRules().getColorIdentity().hasBlack()) {
                    black++;
                    colors++;
                }
                if (card.getRules().getColorIdentity().hasBlue()) {
                    blue++;
                    colors++;
                }
                if (card.getRules().getColorIdentity().hasGreen()) {
                    green++;
                    colors++;
                }
                if (card.getRules().getColorIdentity().hasRed()) {
                    red++;
                    colors++;
                }
                if (card.getRules().getColorIdentity().hasWhite()) {
                    white++;
                    colors++;
                }
                if (colors == 0 && !card.getRules().getType().isLand()) {
                    colorless++;
                } else if (colors > 1) {
                    multi++;
                }
            }

            if (multi > 3)
                contents.getTags().add("multicolor");
            if (colorless > 3)
                contents.getTags().add("colorless");
            if (black > 3)
                contents.getTags().add("black");
            if (blue > 3)
                contents.getTags().add("blue");
            if (green > 3)
                contents.getTags().add("green");
            if (red > 3)
                contents.getTags().add("red");
            if (white > 3)
                contents.getTags().add("white");

            packsAsDecks.add(contents);
        }

        while (packsAsDecks.size() > count) {
            Aggregates.removeRandom(packsAsDecks);
        }

        return packsAsDecks;
    }
}
