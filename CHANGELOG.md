# MyForge change log

What is different in MyForge compared with Forge. Newest first. Every change to the game gets a number and an entry here.

## 3. One link to play (1 January 2027)

**What's new**
- [cavaleirobrancopensante.github.io/MyForge](https://cavaleirobrancopensante.github.io/MyForge/) opens the game itself. It runs inside the page, with no server, no account and no Codespace.
- Saves are kept in the browser. **My saves** downloads a copy or puts one back.

**Changed for it**
- The code that writes out a card's keywords was one very long method, which made the game stop when it ran in a page. It is now split up, with the same result.

**Good to know**
- Playing with friends and Adventure mode are not in this version, and there is no music.
- Saves from the Codespace version cannot be brought over.

## 2. A tavern in the browser version (1 January 2027)

**What's new**
- **Tavern**, under Play with AI, is a board of three events to join for gold. Each is a Draft or Sealed Deck of a different set.
- The three tables have their own stakes: the Hearth table costs 100 gold, the Guild table 250 and the High table 600. You start with 300.
- Every event is a knockout for eight players. One win pays half the fee back, two wins pay one and a half times the fee, and the champion gets four times the fee.
- Once an event is played and its prize collected, its table gets a new one straight away. New events for the whole board cost 25 gold.
- If you cannot pay for any table, the house pays for the Hearth table.
- Your gold and events are saved, and are part of the **My saves** download.

**Fixed**
- When you opened the game on a second device, the first one could sometimes take it back. It now stays with the device you opened last.

**Good to know**
- This is only in the browser version. The Android version has the taverns of Adventure mode.

## 1. Taverns offer several events (1 January 2027)

**What's new**
- Each tavern now has up to three events instead of one. Press **Events** and pick from the list, which shows the type, the set and the price.
- The events in one tavern are always different. Where the world has enough sets, no two are about the same set, and the game tries to mix Draft, Sealed and Jumpstart.
- You can join more than one. Finishing one leaves the others as they are, and its place gets a new event after a day or two.
- The map lists all of a town's events.
- Because taverns mix their events, Sealed comes up more often than before.

**Fixed**
- After 10 wins, a town used to offer the same type of event for months. The type now changes from day to day.

**Good to know**
- A world with only one set, such as Crystal Kingdoms, offers two events: a Draft and a Sealed Deck.
- Works with old saves. An event you already had stays.
- This is in Adventure mode, which is in the Android version but not in the browser version.
- To change the number of events, set `eventsPerInn` in a world's `config.json`.

## Ways to play

- **Android (1 January 2027):** an app of our own, MyForge, which updates from this repository. See the README.
- **Browser (1 January 2027):** one link, with everything except Adventure mode and playing with friends.

## Before the first change

- Forge's code was brought into this repository on 1 January 2027.
