package forge.gamemodes.limited.winston;

import forge.item.PaperCard;

import java.util.List;

/**
 * Something that happened in a Winston draft. Events about the human carry cards; events about every
 * other seat carry only seats, pile numbers and counts, so a log, an animation or a network layer
 * built on them cannot leak what an opponent took or looked at.
 */
public sealed interface WinstonEvent {
    /** The draft begins. {@code firstSeat} plays first. */
    record Started(int seats, int firstSeat) implements WinstonEvent { }

    record TurnStarted(int seat) implements WinstonEvent { }

    /** {@code seat} is now looking at {@code pile}, which holds {@code size} cards. */
    record PileShown(int seat, int pile, int size) implements WinstonEvent { }

    /** The human is looking at these cards. Only the human gets this event. */
    record HumanSees(int pile, List<PaperCard> cards) implements WinstonEvent { }

    /** {@code seat} passed {@code pile}, which grew to {@code newSize}. */
    record Passed(int seat, int pile, int newSize) implements WinstonEvent { }

    record Took(int seat, int pile, int count) implements WinstonEvent { }

    /** The human received these cards, from a pile or from the top of the deck. */
    record HumanGained(List<PaperCard> cards) implements WinstonEvent { }

    /** {@code seat} passed every pile and took the top card of the deck. */
    record BlindDrew(int seat) implements WinstonEvent { }

    /** A card from the deck was put on an emptied pile. */
    record PileRefilled(int pile, int newSize) implements WinstonEvent { }

    record Finished() implements WinstonEvent { }
}
