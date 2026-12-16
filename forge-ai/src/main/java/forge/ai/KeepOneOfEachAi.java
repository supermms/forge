package forge.ai;

import java.util.Arrays;
import java.util.List;

import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.card.CardCollectionView;
import forge.game.card.CardLists;
import forge.game.card.CardPredicates;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.trigger.Trigger;
import forge.game.trigger.TriggerType;
import forge.game.zone.ZoneType;

/**
 * "Each player chooses an artifact, a creature, an enchantment and a planeswalker among the nonland permanents they
 * control, then sacrifices the rest" (Cataclysmic Gearhulk). Without this the AI cast it even when it would lose most
 * of its own board, and chose the Gearhulk itself as both its artifact and its creature, sacrificing every other
 * creature it had.
 */
public final class KeepOneOfEachAi {
    private KeepOneOfEachAi() {
    }

    /** the ChooseCard part of the effect, from an ETB trigger of the card or from the ability itself */
    public static SpellAbility keepAbility(final Card card) {
        for (final Trigger t : card.getTriggers()) {
            if (t.getMode() != TriggerType.ChangesZone || !"Battlefield".equals(t.getParam("Destination"))) {
                continue;
            }
            for (SpellAbility ab = t.ensureAbility(); ab != null; ab = ab.getSubAbility()) {
                if (isKeepChoice(ab)) {
                    return ab;
                }
            }
        }
        return null;
    }

    public static boolean isKeepChoice(final SpellAbility sa) {
        if (sa == null || sa.getApi() != ApiType.ChooseCard || !sa.hasParam("ChooseEach")) {
            return false;
        }
        final SpellAbility sub = sa.getSubAbility();
        return sub != null && sub.getApi() == ApiType.SacrificeAll
                && sub.getParamOrDefault("ValidCards", "").contains("nonChosenCard");
    }

    private static List<String> types(final SpellAbility keep) {
        return Arrays.asList(keep.getParam("ChooseEach").split(" & "));
    }

    /**
     * The permanents a player keeps: for each type in order the best one, a different card when the best was already
     * kept for an earlier type (the Gearhulk is the artifact, a second creature can stay).
     */
    public static CardCollection keeps(final CardCollectionView permanents, final SpellAbility keep) {
        final CardCollection kept = new CardCollection();
        for (final String type : types(keep)) {
            final Card c = pick(permanents, type, kept);
            if (c != null && !kept.contains(c)) {
                kept.add(c);
            }
        }
        return kept;
    }

    private static Card pick(final CardCollectionView permanents, final String type, final CardCollection kept) {
        final CardCollection valids = CardLists.filter(permanents, CardPredicates.isType(type));
        if (valids.isEmpty()) {
            return null;
        }
        final CardCollection fresh = new CardCollection(valids);
        fresh.removeAll(kept);
        return ComputerUtilCard.getBestAI(fresh.isEmpty() ? valids : fresh);
    }

    /** the AI's choice for one type: the same sequence {@link #keeps} plays out, matched by the options offered */
    public static Card chooseKeep(final Player ai, final SpellAbility sa, final Iterable<Card> options) {
        final CardCollection opts = new CardCollection(options);
        if (opts.isEmpty()) {
            return null;
        }
        final CardCollectionView perms = CardLists.filter(opts.get(0).getController().getCardsIn(ZoneType.Battlefield),
                CardPredicates.NON_LANDS);
        final CardCollection kept = new CardCollection();
        for (final String type : types(sa)) {
            final CardCollection valids = CardLists.filter(perms, CardPredicates.isType(type));
            final Card c = pick(perms, type, kept);
            if (c != null && valids.size() == opts.size() && valids.containsAll(opts)) {
                return c;
            }
            if (c != null && !kept.contains(c)) {
                kept.add(c);
            }
        }
        return ComputerUtilCard.getBestAI(opts);
    }

    /** value a player loses: the nonland permanents they do not keep */
    static int loss(final CardCollectionView permanents, final SpellAbility keep) {
        final CardCollection lost = new CardCollection(permanents);
        lost.removeAll(keeps(permanents, keep));
        int value = 0;
        for (final Card c : lost) {
            value += c.isCreature() ? ComputerUtilCard.evaluateCreature(c) : 60 + 25 * c.getCMC();
        }
        return value;
    }

    /** cast only when the opponents lose clearly more than the AI does (the entering card counts as the AI's) */
    public static boolean worthCasting(final Player ai, final Card card) {
        final SpellAbility keep = keepAbility(card);
        if (keep == null) {
            return true;
        }
        final CardCollection mine = CardLists.filter(ai.getCardsIn(ZoneType.Battlefield), CardPredicates.NON_LANDS);
        mine.add(card);
        final int ownLoss = loss(mine, keep);
        int oppLoss = 0;
        for (final Player opp : ai.getOpponents()) {
            oppLoss += loss(CardLists.filter(opp.getCardsIn(ZoneType.Battlefield), CardPredicates.NON_LANDS), keep);
        }
        return oppLoss >= ownLoss + 200;
    }
}
