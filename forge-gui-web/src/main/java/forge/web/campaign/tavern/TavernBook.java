package forge.web.campaign.tavern;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import forge.gamemodes.net.EventFormat;
import forge.gamemodes.tournament.Tournament.AiMatches;
import forge.gamemodes.tournament.Tournament.BetweenRounds;
import forge.gamemodes.tournament.Tournament.GauntletLoss;
import forge.gamemodes.tournament.Tournament.MatchShape;
import forge.gamemodes.tournament.Tournament.Settings;
import forge.gamemodes.tournament.Tournament.Structure;
import forge.localinstance.properties.ForgeConstants;
import forge.util.IHasForgeLog;
import forge.web.protocol.TavernProtocol.TavernStage;
import forge.web.protocol.TavernProtocol.TavernState;
import forge.web.protocol.TavernProtocol.TavernTable;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.IntStream;

/**
 * The tavern's gold and its board, saved after every change. An event's pool and tournament are kept by the Limited pages, under the
 * pool name the event holds, so this only knows which pool is whose and how it ended. Every method may be called from any thread.
 */
public final class TavernBook implements IHasForgeLog {
    public static final int PLAYERS = 8;
    static final int START_GOLD = 300;
    static final int REFRESH = 25;
    /** Each table's fee, and the most games in one of its matches. */
    private static final int[] FEES = {100, 250, 600};
    private static final int[] GAMES = {1, 3, 3};
    /** The prize for 0 to 3 match wins, as a percentage of the fee. Three wins are the whole bracket of eight. */
    private static final int[] PRIZE_PERCENT = {0, 50, 150, 400};
    private static final TavernBook SHARED = new TavernBook(Path.of(ForgeConstants.USER_DIR, "tavern", "tavern.json"));

    /** An event at a table. pool is the name its pool is saved under once it is joined. */
    static final class Seat {
        TavernOffer offer;
        TavernStage stage = TavernStage.OPEN;
        String pool;
        int wins;
    }

    /** What the file holds. */
    private static final class Save {
        private int gold = START_GOLD;
        private int entered;
        private int won;
        private int matchWins;
        private List<Seat> seats = new ArrayList<>();

        private boolean isSound() {
            return seats != null && seats.stream().allMatch(s -> s == null || s.offer != null && s.offer.format() != null && s.offer.block() != null && s.stage != null
                    && (s.stage == TavernStage.OPEN || s.pool != null));
        }
    }

    private final Gson gson = new Gson();
    private final Path file;
    private final Function<Set<String>, TavernOffer> roll;
    private Save save;

    private TavernBook(final Path file) {
        this(file, taken -> TavernOffer.roll(new Random(), taken));
    }

    /** roll makes an event about none of the blocks it is given, or null. */
    TavernBook(final Path file, final Function<Set<String>, TavernOffer> roll) {
        this.file = file;
        this.roll = roll;
    }

    /** The host's tavern. There is one per process, like Forge's other saves. */
    public static TavernBook shared() {
        return SHARED;
    }

    static Settings settings(final int table) {
        return new Settings(Structure.SINGLE_ELIMINATION, 0, GAMES[table], AiMatches.WEIGHTED, BetweenRounds.SIDEBOARD, MatchShape.ONE_V_ONE, GauntletLoss.ENDS);
    }

    private static int prize(final int table, final int wins) {
        return FEES[table] * PRIZE_PERCENT[Math.min(wins, PRIZE_PERCENT.length - 1)] / 100;
    }

    private Save save() {
        if (save == null) {
            save = read();
            fill();
        }
        return save;
    }

    private Save read() {
        if (!Files.exists(file)) {
            return new Save();
        }
        try {
            final Save read = gson.fromJson(Files.readString(file, StandardCharsets.UTF_8), Save.class);
            if (read != null && read.isSound()) {
                return read;
            }
        } catch (final IOException | JsonParseException e) {
            netLog.error(e, "The tavern's save could not be read");
        }
        // The damaged file is kept beside the new one, because it may be mended by hand
        file.toFile().renameTo(new File(file + ".damaged"));
        return new Save();
    }

    private void write() {
        try {
            Files.createDirectories(file.getParent());
            final Path next = Path.of(file + ".new");
            Files.writeString(next, gson.toJson(save), StandardCharsets.UTF_8);
            Files.move(next, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (final IOException e) {
            netLog.error(e, "The tavern could not be saved");
        }
    }

    /** Puts an event on every empty table. Rolling can fail when the player excludes nearly every set, and the table then stays empty. */
    private void fill() {
        while (save.seats.size() < FEES.length) {
            save.seats.add(null);
        }
        boolean changed = false;
        for (int i = 0; i < FEES.length; i++) {
            if (save.seats.get(i) != null) {
                continue;
            }
            final Set<String> taken = new HashSet<>();
            save.seats.stream().filter(s -> s != null).forEach(s -> taken.add(s.offer.block()));
            final TavernOffer offer = roll.apply(taken);
            if (offer != null) {
                final Seat seat = new Seat();
                seat.offer = offer;
                save.seats.set(i, seat);
                changed = true;
            }
        }
        if (changed) {
            write();
        }
    }

    private Seat seat(final int table, final TavernStage stage) {
        final Seat seat = table < 0 || table >= FEES.length ? null : save().seats.get(table);
        return seat != null && seat.stage == stage ? seat : null;
    }

    /** The house pays for the first table once the player can pay for no table and has nothing left to win, so the gold never runs out for good. */
    private boolean isFree(final int table) {
        final Save s = save();
        return table == 0 && s.gold < FEES[0] && s.seats.stream().allMatch(seat -> seat == null || seat.stage == TavernStage.OPEN);
    }

    public synchronized TavernState state() {
        final Save s = save();
        final List<TavernTable> tables = new ArrayList<>();
        for (int i = 0; i < FEES.length; i++) {
            final Seat seat = s.seats.get(i);
            if (seat != null) {
                final int table = i;
                tables.add(new TavernTable(i, seat.offer.format(), seat.offer.block(), seat.offer.art(), GAMES[i], FEES[i],
                        seat.stage == TavernStage.OPEN && isFree(i), IntStream.range(0, PRIZE_PERCENT.length).mapToObj(w -> prize(table, w)).toList(),
                        seat.stage, seat.wins));
            }
        }
        return new TavernState(s.gold, REFRESH, s.entered, s.won, s.matchWins, tables);
    }

    /** Pays for a table's event and names its pool. Returns null when it cannot be joined. */
    synchronized Seat join(final int table) {
        final Seat seat = seat(table, TavernStage.OPEN);
        if (seat == null) {
            return null;
        }
        final int fee = isFree(table) ? 0 : FEES[table];
        if (save.gold < fee) {
            return null;
        }
        save.gold -= fee;
        save.entered++;
        seat.stage = TavernStage.JOINED;
        // Some set names hold characters that a file name may not, such as a colon. The number keeps two events of one set apart
        final String set = seat.offer.block().replaceAll("[\\\\/:*?\"<>|]", "").replaceAll("\\s+", " ").trim();
        seat.pool = "Tavern " + save.entered + " " + (set.length() > 40 ? set.substring(0, 40).trim() : set);
        write();
        return seat;
    }

    synchronized Seat joined(final int table) {
        return seat(table, TavernStage.JOINED);
    }

    /** Whether the pool is being played for a prize, so its tournament is not the player's to choose. */
    public synchronized boolean owns(final EventFormat kind, final String pool) {
        return owner(kind, pool) != null;
    }

    /** Whether the pool was made for an event still on the board, played out or not. */
    public synchronized boolean holds(final EventFormat kind, final String pool) {
        return save().seats.stream().anyMatch(s -> s != null && s.pool != null && s.offer.format() == kind && s.pool.equals(pool));
    }

    private Seat owner(final EventFormat kind, final String pool) {
        return save().seats.stream().filter(s -> s != null && s.stage == TavernStage.JOINED && s.offer.format() == kind && s.pool.equals(pool)).findFirst().orElse(null);
    }

    /** The player's part in a pool's tournament is over. Only the first report counts, so playing the pool again wins nothing more. */
    public synchronized void finished(final EventFormat kind, final String pool, final int wins) {
        final Seat seat = owner(kind, pool);
        if (seat == null) {
            return;
        }
        seat.stage = TavernStage.DONE;
        seat.wins = wins;
        save.matchWins += wins;
        if (wins >= PRIZE_PERCENT.length - 1) {
            save.won++;
        }
        write();
    }

    /** Pays a finished event's prize and puts a new event on its table. */
    synchronized boolean collect(final int table) {
        final Seat seat = seat(table, TavernStage.DONE);
        if (seat == null) {
            return false;
        }
        save.gold += prize(table, seat.wins);
        clear(table);
        return true;
    }

    /** Leaves a joined event for good. The fee is not paid back, and its pool stays among the player's own. */
    synchronized boolean giveUp(final int table) {
        if (seat(table, TavernStage.JOINED) == null) {
            return false;
        }
        clear(table);
        return true;
    }

    private void clear(final int table) {
        save.seats.set(table, null);
        write();
        fill();
    }

    /** Pays for new events in place of the ones nobody has joined. */
    synchronized boolean refresh() {
        final Save s = save();
        if (s.gold < REFRESH || s.seats.stream().noneMatch(seat -> seat != null && seat.stage == TavernStage.OPEN)) {
            return false;
        }
        s.gold -= REFRESH;
        s.seats.replaceAll(seat -> seat != null && seat.stage == TavernStage.OPEN ? null : seat);
        write();
        fill();
        return true;
    }
}
