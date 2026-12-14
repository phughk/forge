# Ticket 07: Auction draft

Run `/egm:egm-brainstorm` with the following concept.

## Concept

Add an auction draft mode. Players start with a configurable budget. Items are put up for bid. Each completed biddable adds a configurable amount to every player's budget. The biddable is configurable: for example 1 card, or 5 cards at a time, drawn from all the boosters shuffled together.

## Questions to drill into

- Bid format: open ascending, sealed bid, or Dutch? Who nominates and in what order?
- Tie and no-bid rules: who gets a card nobody bids on? What if all players are out of money?
- Does unspent budget carry over? Is there a minimum bid?
- When the biddable is a group of 5 cards, is it one lot taken whole?
- How does the AI value a card in money? It needs a price model from card rankings and its own budget and needs. This is the hardest part; do not leave it vague.
- Network and mobile support?

## Likely objections to prepare for

- AI valuation can easily be exploited by a human who bids just above the AI's cap every time.
- A bid UI is a new kind of interaction for Forge; look for a minimal version.
