package forge.adventure.util;

import forge.adventure.util.AdventureEventController.EventFormat;
import org.testng.Assert;
import org.testng.annotations.Test;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public class AdventureEventControllerTest {
    private static final long DAY = 20819;

    private static EventFormat roll(int town, long day, int slot, boolean beginner) {
        long seed = AdventureEventController.getEventSeed(715567L * town + "Waste Town/../maps/map/town_" + town % 7 + ".tmx", day, slot);
        return AdventureEventController.rollFormat(new Random(seed), beginner);
    }

    @Test
    public void aTownChangesFormatOverAMonth() {
        int stuck = 0;
        for (int town = 0; town < 500; town++) {
            Set<EventFormat> seen = new HashSet<>();
            for (int day = 0; day < 30; day++)
                seen.add(roll(town, DAY + day, 0, false));
            if (seen.size() == 1)
                stuck++;
        }
        Assert.assertTrue(stuck < 5, stuck + " of 500 towns kept one format for 30 days");
    }

    @Test
    public void formatsKeepTheirOdds() {
        Map<EventFormat, Integer> count = new EnumMap<>(EventFormat.class);
        for (int town = 0; town < 10000; town++)
            count.merge(roll(town, DAY, town % 3, true), 1, Integer::sum);
        Assert.assertEquals(count.get(EventFormat.Jumpstart), 3000, 250d);
        Assert.assertEquals(count.get(EventFormat.Sealed), 1750, 250d);
        for (int town = 0; town < 1000; town++)
            Assert.assertNotEquals(roll(town, DAY, 0, false), EventFormat.Jumpstart);
    }

    @Test
    public void theFirstWishThatCanBeMetWins() {
        Iterator<Integer> rolls = List.of(1, 1, 1, 1, 1, 1, 1, 4, 3).iterator();
        Assert.assertEquals(AdventureEventController.<Integer>pickVaried(rolls::next, n -> n > 9, n -> n > 3), Integer.valueOf(4));
        Assert.assertNull(AdventureEventController.<Integer>pickVaried(() -> 1, n -> n > 9, n -> n > 3));
        Assert.assertNull(AdventureEventController.<Integer>pickVaried(() -> null, n -> true));
    }
}
