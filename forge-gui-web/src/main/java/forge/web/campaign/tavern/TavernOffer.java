package forge.web.campaign.tavern;

import forge.StaticData;
import forge.card.CardEdition;
import forge.card.CardRarity;
import forge.game.GameFormat;
import forge.gamemodes.limited.BoosterDraft;
import forge.gamemodes.limited.SealedCardPoolGenerator;
import forge.gamemodes.net.EventFormat;
import forge.item.PaperCard;
import forge.model.CardBlock;
import forge.model.FModel;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;

/** What an event is played with: its format, its block, and the set of each pack as the Limited pages name it. art is the image key of a card of the set. */
record TavernOffer(EventFormat format, String block, String combo, String art) {
    /** Sets whose boosters need rules of their own, such as Commander's drafts, and the first ones, whose cards were never meant for it. Adventure's inns leave out the same ones. */
    private static final Set<String> LEFT_OUT = Set.of("LEA", "LEB", "2ED", "30A", "CNS", "CN2", "CMR", "CLB", "CMM");
    private static final int SEALED_PERCENT = 30;
    private static final int TRIES = 20;

    /** Rolls an event about none of the taken blocks. Returns null if the game has no set left to offer. */
    static TavernOffer roll(final Random random, final Set<String> taken) {
        for (int i = 0; i < TRIES; i++) {
            final EventFormat format = random.nextInt(100) < SEALED_PERCENT ? EventFormat.SEALED : EventFormat.BOOSTER_DRAFT;
            final List<CardBlock> blocks = blocks(pool(random.nextInt(100)), taken);
            if (blocks.isEmpty()) {
                continue;
            }
            final List<TavernOffer> offers = offers(blocks.get(random.nextInt(blocks.size())), format, random);
            if (!offers.isEmpty()) {
                return offers.get(random.nextInt(offers.size()));
            }
        }
        return null;
    }

    /** Every event that a block can be played as, one for each of its pack combinations. */
    private static List<TavernOffer> offers(final CardBlock block, final EventFormat format, final Random random) {
        final String art = art(block, random);
        return combos(block, format).stream().map(combo -> new TavernOffer(format, block.getName(), combo, art)).toList();
    }

    /** Every event that can ever be on the board. */
    static List<TavernOffer> all() {
        final List<TavernOffer> out = new ArrayList<>();
        final Random random = new Random();
        for (final EventFormat format : List.of(EventFormat.BOOSTER_DRAFT, EventFormat.SEALED)) {
            // Vintage allows every set the other pools do
            blocks(legal(FModel.getFormats().getVintage()), Set.of()).forEach(b -> out.addAll(offers(b, format, random)));
        }
        return out;
    }

    /** The sets an event is drawn from, newer ones more often, in the shares Adventure's inns use. Each pool leaves out Standard's sets, which have their own. */
    private static Predicate<CardEdition> pool(final int roll) {
        final Predicate<CardEdition> standard = legal(FModel.getFormats().getStandard());
        if (roll < 30) {
            return standard;
        }
        return legal(roll < 60 ? FModel.getFormats().getPioneer() : roll < 80 ? FModel.getFormats().getModern() : FModel.getFormats().getVintage())
                .and(standard.negate());
    }

    private static Predicate<CardEdition> legal(final GameFormat format) {
        return e -> format.isSetLegal(e.getCode());
    }

    private static List<CardBlock> blocks(final Predicate<CardEdition> pool, final Set<String> taken) {
        final Set<String> excluded = FModel.getExcludedEditionCodes();
        final Predicate<CardEdition> playable = pool.and(CardEdition::hasBoosterTemplate)
                .and(e -> !LEFT_OUT.contains(e.getCode()) && !excluded.contains(e.getCode()));
        final List<CardBlock> out = new ArrayList<>();
        for (final CardBlock b : FModel.getBlocks()) {
            // A block of only meta sets, such as Jumpstart's, has no sets to draft
            if (!b.getSets().isEmpty() && BoosterDraft.isDraftable(b, true) && !taken.contains(b.getName()) && !b.getName().startsWith("Alchemy") && b.getSets().stream().allMatch(playable)) {
                out.add(b);
            }
        }
        return out;
    }

    /** The pack combinations the Limited pages accept for the block. It is empty for a block whose packs are chosen one by one. */
    private static List<String> combos(final CardBlock block, final EventFormat format) {
        if (format == EventFormat.BOOSTER_DRAFT) {
            final List<String> sets = BoosterDraft.blockSets(block);
            return sets.size() == 1 ? sets : BoosterDraft.presetCombos(block, sets);
        }
        try {
            return SealedCardPoolGenerator.blockCombos(block);
        } catch (final RuntimeException e) {
            // A block with no combination for its pack count, which the sealed form leaves out too
            return List.of();
        }
    }

    private static String art(final CardBlock block, final Random random) {
        final CardEdition edition = block.getSets().get(0);
        final List<PaperCard> cards = StaticData.instance().getCommonCards().getAllCards(edition).stream()
                .filter(c -> (c.getRarity() == CardRarity.MythicRare || c.getRarity() == CardRarity.Rare) && !c.getRules().getType().isLand()).toList();
        return cards.isEmpty() ? null : cards.get(random.nextInt(cards.size())).getImageKey(false);
    }
}
