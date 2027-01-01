package forge.web.campaign.tavern;

import forge.gamemodes.limited.LimitedPoolType;
import forge.gamemodes.net.EventFormat;
import forge.web.WebTestSupport;
import forge.web.limited.OfflinePools;
import forge.web.protocol.FromBrowser.DraftStart;
import org.testng.Assert;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

/** Tests the events the tavern can offer against Forge's own sets. */
public class TavernOfferTest {
    @BeforeClass
    public void loadSets() {
        WebTestSupport.initModel();
    }

    // Fails if the board can offer an event that the Limited pages would refuse once its fee is paid
    @Test
    public void everyOfferCanBePlayed() {
        final Random random = new Random(7);
        final Set<String> drafts = new TreeSet<>();
        final Set<String> sealed = new TreeSet<>();
        for (int i = 0; i < 600; i++) {
            final TavernOffer o = TavernOffer.roll(random, Set.of("Bloomburrow"));
            Assert.assertNotNull(o);
            Assert.assertNotEquals(o.block(), "Bloomburrow");
            (o.format() == EventFormat.SEALED ? sealed : drafts).add(o.block() + " [" + o.combo() + "]");
            if (o.format() == EventFormat.BOOSTER_DRAFT) {
                Assert.assertNotNull(OfflinePools.draft(new DraftStart(LimitedPoolType.Block, o.block(), o.combo(), null, null, null, null,
                        TavernBook.PLAYERS, TavernBook.settings(0))), o.toString());
            }
        }
        System.out.println("TAVERN drafts " + drafts);
        System.out.println("TAVERN sealed " + sealed);
        Assert.assertTrue(drafts.size() > 30, drafts.toString());
        Assert.assertTrue(sealed.size() > 20, sealed.toString());
    }
}
