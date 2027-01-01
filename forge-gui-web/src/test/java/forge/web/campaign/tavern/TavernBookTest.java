package forge.web.campaign.tavern;

import forge.gamemodes.net.EventFormat;
import forge.gamemodes.tournament.Tournament;
import forge.gamemodes.tournament.Tournament.Decided;
import forge.gamemodes.tournament.system.TournamentPairing;
import forge.web.protocol.TavernProtocol.TavernStage;
import forge.web.protocol.TavernProtocol.TavernState;
import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

/** Tests the tavern's gold and board without playing its events. */
public class TavernBookTest {
    private Path dir;
    private int rolled;

    @BeforeMethod
    public void makeFolder() throws IOException {
        dir = Files.createTempDirectory("tavern");
        rolled = 0;
    }

    @AfterMethod
    public void removeFolder() throws IOException {
        try (var files = Files.list(dir)) {
            for (final Path p : files.toList()) {
                Files.delete(p);
            }
        }
        Files.delete(dir);
    }

    private TavernBook book() {
        return new TavernBook(dir.resolve("tavern.json"), this::offer);
    }

    private TavernOffer offer(final Set<String> taken) {
        final String block = "Set: " + ++rolled;
        Assert.assertFalse(taken.contains(block));
        return new TavernOffer(EventFormat.SEALED, block, "A/A/A", null);
    }

    private static TavernStage stage(final TavernBook book, final int table) {
        return book.state().tables().get(table).stage();
    }

    @Test
    public void aWonEventPaysOnceAndIsReplaced() {
        final TavernBook book = book();
        final String pool = book.join(0).pool;
        Assert.assertFalse(pool.contains(":"), pool);
        Assert.assertEquals(book.state().gold(), 200);
        Assert.assertTrue(book.owns(EventFormat.SEALED, pool));
        Assert.assertFalse(book.owns(EventFormat.BOOSTER_DRAFT, pool));
        book.finished(EventFormat.SEALED, pool, 3);
        // The pool can be played again, which must not count
        book.finished(EventFormat.SEALED, pool, 1);
        Assert.assertFalse(book.owns(EventFormat.SEALED, pool));
        Assert.assertTrue(book.holds(EventFormat.SEALED, pool));
        Assert.assertTrue(book.collect(0));
        Assert.assertFalse(book.collect(0));
        final TavernState s = book.state();
        Assert.assertEquals(s.gold(), 600);
        Assert.assertEquals(s.won(), 1);
        Assert.assertEquals(s.matchWins(), 3);
        Assert.assertEquals(s.tables().size(), 3);
        Assert.assertEquals(s.tables().get(0).stage(), TavernStage.OPEN);
        Assert.assertEquals(s.tables().get(0).set(), "Set: 4");
    }

    @Test
    public void theBoardOutlivesARestart() {
        final TavernBook before = book();
        before.join(1);
        final TavernState saved = before.state();
        Assert.assertEquals(book().state(), saved);
        Assert.assertEquals(saved.gold(), 50);
    }

    @Test
    public void theHousePaysOnlyWhenNothingElseIsLeft() {
        final TavernBook book = book();
        book.join(1);
        Assert.assertFalse(book.state().tables().get(0).free(), "an event is still being played");
        Assert.assertNull(book.join(0));
        Assert.assertTrue(book.giveUp(1));
        Assert.assertTrue(book.state().tables().get(0).free());
        Assert.assertFalse(book.state().tables().get(1).free());
        Assert.assertNotNull(book.join(0));
        Assert.assertEquals(book.state().gold(), 50);
    }

    @Test
    public void newEventsLeaveAJoinedOne() {
        final TavernBook book = book();
        final String set = book.state().tables().get(0).set();
        book.join(0);
        Assert.assertTrue(book.refresh());
        final TavernState s = book.state();
        Assert.assertEquals(s.gold(), 175);
        Assert.assertEquals(s.tables().get(0).set(), set);
        Assert.assertEquals(stage(book, 0), TavernStage.JOINED);
        Assert.assertEquals(s.tables().get(1).set(), "Set: 4");
    }

    @Test
    public void aDamagedSaveIsKeptAside() throws IOException {
        Files.writeString(dir.resolve("tavern.json"), "{\"gold\":5,\"seats\":[{\"wins\":1}]}");
        Assert.assertEquals(book().state().gold(), 300);
        Assert.assertTrue(Files.exists(dir.resolve("tavern.json.damaged")));
    }

    // Fails if the bracket counts wins another way than the prizes do, so a champion would be paid for fewer
    @Test
    public void theChampionOfABracketHasTheTopPrize() {
        for (int lostIn = 1; lostIn <= 4; lostIn++) {
            final Tournament t = new Tournament("Test", TavernBook.settings(1), IntStream.range(0, TavernBook.PLAYERS).mapToObj(i -> "P" + i).toList(), 1);
            while (!t.view().over() && !t.view().entrants().get(0).out()) {
                final boolean wins = t.view().round() < lostIn;
                for (final TournamentPairing p : t.undecided()) {
                    final int side = Tournament.entrants(p).indexOf(0);
                    final int winner = side < 0 ? 0 : wins ? side : 1 - side;
                    t.report(p, winner, winner == 0 ? List.of(2, 0) : List.of(0, 2), Decided.PLAYED);
                }
            }
            Assert.assertEquals(t.view().standing(0).wins(), lostIn - 1);
            final TavernBook book = book();
            book.finished(EventFormat.SEALED, book.join(1).pool, t.view().standing(0).wins());
            book.collect(1);
            Assert.assertEquals(book.state().gold(), 50 + new int[] {0, 125, 375, 1000}[lostIn - 1]);
            dir.resolve("tavern.json").toFile().delete();
        }
    }
}
