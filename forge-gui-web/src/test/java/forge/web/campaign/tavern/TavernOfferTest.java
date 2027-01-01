package forge.web.campaign.tavern;

import forge.gamemodes.limited.LimitedPoolType;
import forge.gamemodes.net.EventFormat;
import forge.web.WebTestSupport;
import forge.web.limited.OfflinePools;
import forge.web.protocol.FromBrowser.DraftStart;
import forge.web.protocol.FromBrowser.SealedCreate;
import org.testng.Assert;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** Tests the events the tavern can offer against Forge's own sets. */
public class TavernOfferTest {
    @BeforeClass
    public void loadSets() {
        WebTestSupport.initModel();
    }

    // Fails if the board can offer an event that the Limited pages would refuse once its fee is paid
    @Test
    public void everyOfferCanBePlayed() {
        final List<String> wrong = new ArrayList<>();
        final List<TavernOffer> all = TavernOffer.all();
        for (final TavernOffer o : all) {
            try {
                if (o.format() == EventFormat.BOOSTER_DRAFT) {
                    Assert.assertNotNull(OfflinePools.draft(new DraftStart(LimitedPoolType.Block, o.block(), o.combo(), null, null, null, null,
                            TavernBook.PLAYERS, TavernBook.settings(0))).get());
                } else {
                    Assert.assertNotNull(OfflinePools.create(new SealedCreate(LimitedPoolType.Block, o.block(), o.combo(), null, null, null, 0, "Tavern test",
                            true, 2, TavernBook.settings(0)), "Tavern test"));
                }
            } catch (final RuntimeException | AssertionError e) {
                wrong.add(o + ": " + e);
            }
        }
        Assert.assertTrue(all.size() > 200, "only " + all.size());
        Assert.assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }

    @Test
    public void aTakenSetIsNotOfferedAgain() {
        final Random random = new Random(7);
        for (int i = 0; i < 200; i++) {
            final TavernOffer o = TavernOffer.roll(random, Set.of("Bloomburrow"));
            Assert.assertNotNull(o);
            Assert.assertNotEquals(o.block(), "Bloomburrow");
        }
    }
}
