package forge.web.campaign.tavern;

import forge.game.GameView;
import forge.util.Localizer;
import forge.web.WebSession;
import forge.web.WebSession.InCampaign;
import forge.web.WebSession.Stage;
import forge.web.campaign.Campaign;
import forge.web.limited.OfflineLimited;
import forge.web.protocol.BrowserChannel;
import forge.web.protocol.CampaignProtocol.CampaignResult;
import forge.web.protocol.Commands;
import forge.web.protocol.TavernProtocol.TavernDo;

import java.util.List;

/** The tavern as a campaign mode. It has one save and no matches of its own: joining an event moves the browser to the Limited pages, which play it. */
public final class TavernGame implements Campaign {
    public static final String MODE = "tavern";

    public static final Commands<TavernGame> COMMANDS = new Commands<TavernGame>().on(TavernDo.class, TavernGame::act);

    private final TavernBook book;
    private final OfflineLimited limited;
    /** The session this mode belongs to, known from its first command. */
    private Host host;

    public TavernGame(final TavernBook book, final OfflineLimited limited) {
        this.book = book;
        this.limited = limited;
    }

    @Override
    public boolean handles(final Record command) {
        return COMMANDS.handles(command);
    }

    /** With a single save there is no list of them, so the board is the page shown with none open. */
    @Override
    public Record saves() {
        return book.state();
    }

    @Override
    public String open(final String save) {
        return null;
    }

    @Override
    public List<Record> page() {
        return List.of(book.state());
    }

    @Override
    public CampaignResult gameOver(final GameView hostGame) {
        return null;
    }

    @Override
    public void left(final String choice) {
    }

    @Override
    public void handle(final BrowserChannel channel, final Record command, final String save, final Host h) {
        host = h;
        COMMANDS.run(this, channel, command);
    }

    private void act(final BrowserChannel channel, final TavernDo d) {
        final Stage here = host.session().stage();
        if (!host.hosting() || d.act() == null || !(here instanceof InCampaign)) {
            return;
        }
        switch (d.act()) {
            case JOIN -> {
                // The Limited pages run one draft at a time, so the fee is not taken for a second
                if (limited.draft() != null) {
                    channel.send(WebSession.error(Localizer.getInstance().getMessage("lblWebSessionDraftRunning")));
                    return;
                }
                if (book.join(d.table()) == null) {
                    host.show();
                    return;
                }
                play(channel, here, d.table());
            }
            case PLAY -> play(channel, here, d.table());
            case GIVE_UP -> {
                book.giveUp(d.table());
                host.show();
            }
            case COLLECT -> {
                book.collect(d.table());
                host.show();
            }
            case REFRESH -> {
                book.refresh();
                host.show();
            }
        }
    }

    private void play(final BrowserChannel channel, final Stage here, final int table) {
        final TavernBook.Seat seat = book.joined(table);
        if (seat != null) {
            limited.openEvent(channel, here, seat.offer.format(), seat.offer.block(), seat.offer.combo(), seat.pool, TavernBook.PLAYERS, TavernBook.settings(table));
        }
    }
}
