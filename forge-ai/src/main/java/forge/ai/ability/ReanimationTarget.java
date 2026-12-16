package forge.ai.ability;

import java.util.Map;

import forge.ai.ComputerUtilCard;
import forge.game.Game;
import forge.game.ability.AbilityKey;
import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.card.CardCollectionView;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.spellability.SpellAbilityStackInstance;
import forge.game.trigger.Trigger;
import forge.game.trigger.TriggerType;
import forge.game.zone.ZoneType;

/**
 * Which creature card to bring back from a graveyard to the battlefield.
 * <p>
 * The old rule took the most expensive card (a tie went to the last one in the list), so Liliana, Death's Majesty
 * brought back a vanilla Gempalm Polluter next to a Grave Titan of the same mana value, and only Karmic Guide was
 * known, by name, to bring another creature with it. Here each candidate gets the creature evaluation (which already
 * counts the mana value a little), a bonus for a good enter trigger, and, when its enter trigger reanimates another
 * creature (Karmic Guide, Phyrexian Delver, Sun Titan...), the value of the best card it would bring back. A card that a
 * trigger on the stack is already returning (Valkyrie's Call) and a second copy of a legendary we control are left for
 * last.
 */
public final class ReanimationTarget {

    private static final int GOOD_ETB = 40;
    private static final int WASTED = 1000;

    private ReanimationTarget() { }

    /** The best of {@code list} for {@code sa}, or null when the list has no creature card (then the old rule decides). */
    public static Card choose(final Player ai, final SpellAbility sa, final CardCollectionView list) {
        Card best = null;
        int bestScore = Integer.MIN_VALUE;
        for (final Card c : list) {
            if (!c.isCreature()) {
                continue;
            }
            final int s = score(ai, c, list, true);
            if (s > bestScore) {
                bestScore = s;
                best = c;
            }
        }
        return best;
    }

    static int score(final Player ai, final Card c, final CardCollectionView candidates, final boolean withChain) {
        int s = ComputerUtilCard.evaluateCreature(c);
        try {
            if (ChangeZoneAi.hasHarmfulEtb(ai, c)) {
                s -= GOOD_ETB;
            } else if (ChangeZoneAi.hasBeneficialEtb(ai, c)) {
                s += GOOD_ETB;
            }
            if (withChain) {
                s += chainValue(ai, c);
            }
            if (alreadyReturning(ai.getGame(), c) || legendaryWeHave(ai, c)) {
                s -= WASTED;
            }
        } catch (final RuntimeException e) {
            // the evaluation alone is still a sound choice
        }
        return s;
    }

    /** The value of the best other creature card that {@code c}'s own enter trigger would put onto the battlefield. */
    static int chainValue(final Player ai, final Card c) {
        int best = 0;
        for (final Trigger t : c.getTriggers()) {
            if (t.getMode() != TriggerType.ChangesZone || !"Battlefield".equals(t.getParam("Destination"))
                    || !t.getParamOrDefault("ValidCard", "").startsWith("Card.Self")) {
                continue;
            }
            for (SpellAbility e = t.ensureAbility(); e != null; e = e.getSubAbility()) {
                if (e.getApi() != ApiType.ChangeZone || !e.usesTargeting()
                        || !"Graveyard".equals(e.getParam("Origin")) || !"Battlefield".equals(e.getParam("Destination"))) {
                    continue;
                }
                final String valid = e.getParamOrDefault("ValidTgts", "Creature.YouCtrl");
                for (final Card other : ai.getCardsIn(ZoneType.Graveyard)) {
                    if (other == c || !other.isCreature() || !other.isValid(valid.split(","), ai, c, e)) {
                        continue;
                    }
                    best = Math.max(best, score(ai, other, CardCollection.EMPTY, false));
                }
            }
        }
        return best;
    }

    /** A trigger on the stack (Valkyrie's Call, undying...) is already putting this very card back onto the battlefield. */
    static boolean alreadyReturning(final Game game, final Card c) {
        for (final SpellAbilityStackInstance si : game.getStack()) {
            for (SpellAbility e = si.getSpellAbility(); e != null; e = e.getSubAbility()) {
                if (e.getApi() != ApiType.ChangeZone || e.usesTargeting()
                        || !"Battlefield".equals(e.getParam("Destination"))) {
                    continue;
                }
                final Map<AbilityKey, Object> objs = e.getTriggeringObjects();
                if (objs == null) {
                    continue;
                }
                for (final AbilityKey k : new AbilityKey[] {AbilityKey.Card, AbilityKey.NewCard, AbilityKey.CardLKI}) {
                    final Object o = objs.get(k);
                    if (o instanceof Card && ((Card) o).getId() == c.getId()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    static boolean legendaryWeHave(final Player ai, final Card c) {
        if (!c.getType().isLegendary()) {
            return false;
        }
        for (final Card k : ai.getCardsIn(ZoneType.Battlefield)) {
            if (k.getName().equals(c.getName())) {
                return true;
            }
        }
        return false;
    }
}
