package forge.web.protocol;

import forge.gamemodes.net.EventFormat;
import forge.web.protocol.MessageJson.Command;
import forge.web.protocol.MessageJson.Message;
import forge.web.protocol.MessageJson.Nullable;

import java.util.List;

/** The tavern's messages, in both directions. */
public final class TavernProtocol {
    private TavernProtocol() {
    }

    /** OPEN can be joined, JOINED has been paid for and is being played, and DONE waits for its prize to be collected. */
    public enum TavernStage { OPEN, JOINED, DONE }

    /** PLAY goes on with a joined event. REFRESH is about the whole board, and its table is ignored. */
    public enum TavernAct { JOIN, PLAY, GIVE_UP, COLLECT, REFRESH }

    @Command("tavernDo")
    public record TavernDo(TavernAct act, int table) {
    }

    /** One table's event. prizes is the gold for 0, 1, 2 and 3 match wins, and wins is how many the player had once it is DONE. free says the house pays the fee. */
    public record TavernTable(int table, EventFormat format, String set, @Nullable String art, int games, int fee, boolean free, List<Integer> prizes,
            TavernStage stage, int wins) {
    }

    /** The whole board. refresh is what new events cost. entered, won and matchWins count over the tavern's whole life. */
    @Message("tavernState")
    public record TavernState(int gold, int refresh, int entered, int won, int matchWins, List<TavernTable> tables) {
    }
}
