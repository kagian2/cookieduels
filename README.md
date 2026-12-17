<p align="center"><img src="assets/banner.png" alt="CookieDuels" width="100%"></p>

# CookieDuels

A Paper 1.21.11 duels plugin built around the MCTiers gamemodes. Ops edit every kit in-game, players pick the kit, rounds, arena and time limit from a chest GUI, and every match ends with a clickable inventory summary.

## Features

- **All MCTiers modes out of the box:** Sword, Axe, Mace, Pot, NethPot, UHC, SMP and Crystal, plus Cart and Diamond SMP. These are starting points; ops can change any of them.
- **In-game kit editing:** `/kit edit <name>` loads the kit into your inventory, `/kit save` stores it. `/kit` opens a GUI for icons, rules, effects and the end-of-match counter item.
- **Player layouts:** `/layout` lets players rearrange a kit. Items can be moved but never added or removed.
- **Duel GUI:** `/duel <player>` picks the kit, Bo1/Bo3/Bo5/Bo7, an arena (or random) and a per-round time limit. The target gets clickable `[ACCEPT]` / `[DENY]` buttons.
- **Clean rounds:** every round gives full health, a full hunger bar with **zero saturation**, a fresh kit and a frozen 3-2-1 countdown. The arena is rolled back between rounds.
- **Match summary:** clickable buttons open each player's final inventory. Chat also shows the winner's average armor durability and pots, totems or gapples left.
- **Bow boosting:** vanilla self-hit knockback, made reliable. The plugin traces the arrow against the shooter's hitbox one tick ahead, so boosts never silently miss.
- **Shield stuns:** after an axe disables a shield, an uncharged hit within 2 ticks pops the defender 0.8 blocks up. Both numbers are configurable.
- **Arenas:** build or paste them however you like, then register them with a wand. Every block change (building, explosions, liquids, fire, pistons) is recorded and restored.
- **Ranked queue + Elo:** `/queue` opens a kit picker (or `/queue <kit>`) and matches you with the closest-rated opponent on any free arena — no lobby needed, you're pulled in from wherever you are and returned afterwards. Per-kit Elo with an MCTiers-style HT1–LT5 ladder; `/leaderboard` and `/top <kit>` show the rankings.
- **Tournaments:** `/tournament create <kit> [bo3]`, players `/tournament join`, host `/tournament start`. Single elimination with byes, auto-advancing rounds, walkovers for offline players, and a server-wide champion announcement. `/tournament info` shows the bracket.
- **Combat feel:** floating damage numbers, hit sounds that rise with your combo, a combo title every 5 hits, and a live sidebar scoreboard (kit, round, score, opponent HP, your CPS and combo, and your ranked Elo).
- **Crossplay-friendly:** every clickable prompt has a typable fallback and all menus are chest GUIs, so Bedrock players on Geyser/Floodgate can use everything.
- **Also:** parties (team duels, party FFA and split), spectating, per-kit stats with win streaks, `/forfeit`, and SQLite storage. Inventories are restored even after a crash.

> Upgrading from v1.0.0 (named "Duels")? Your `plugins/Duels` folder is moved to `plugins/CookieDuels` automatically on first start.

## Requirements

- Paper 1.21.11
- Java 21+

## Install

1. Download `CookieDuels-1.3.0.jar` from the [latest release](../../releases/latest).
2. Drop it in your server's `plugins/` folder and restart.
3. Set it up in-game:

```
/duels setlobby                 # where players return after a match
/arena wand                     # select two opposite corners of your arena
/arena create <name>
/arena setspawn <name> 1        # stand on each spawn
/arena setspawn <name> 2
```

Your arena is now ready, so `/duel <player>` works.

## Commands

| Command | Description |
| --- | --- |
| `/duel <player>` | Open the duel GUI (party leaders: party vs party) |
| `/duel accept\|deny <player>` | Answer a request |
| `/forfeit` | Leave your current match |
| `/layout [kit]` | Rearrange your kit layout (`save`, `cancel`, `reset <kit>`) |
| `/party create\|invite\|accept\|leave\|kick\|disband\|list\|chat` | Parties |
| `/party ffa\|split <kit> [first-to]` | Party games |
| `/spectate <player>\|leave\|toggle` | Watch a match, or close yours to spectators |
| `/stats [player]` | Per-kit wins, losses, K/D and streaks |
| `/kit ...` | **Admin.** Create, edit, configure, rename, delete or give kits |
| `/arena ...` | **Admin.** wand, create, setregion, setspawn, kits, toggle, tp, list, delete |
| `/duels setlobby\|reload\|matches\|end <player>` | **Admin.** Server tools (aliases: `/cookieduels`, `/cd`) |

Permission: `duels.admin` (default: op).

## Kit rules

Each kit has these toggles in `/kit settings <name>`:

| Rule | Description |
| --- | --- |
| Building | Players may place blocks inside the arena |
| Break arena blocks | Players may break the arena's own blocks |
| Explosion block damage | Explosions may destroy blocks |
| Natural regeneration | Health regenerates naturally |
| Hunger | Hunger drains during the match |
| Fall damage | Players take fall damage |
| Item dropping | Players may drop items |
| Bow boosting | Bow boosting is enabled |
| Shield stuns | Shield stuns are enabled |

The kit also stores its effects and a "summary counter" item, for example a splash healing potion for Pot.

## Configuration

`plugins/CookieDuels/config.yml` holds the brand name/prefix, the countdown, round delay, time-limit choices, the in-match command whitelist, combat feel, and the bow-boost and shield-stun settings:

```yaml
name: "CookieDuels"   # scoreboard title + help headers
prefix: "..."         # chat prefix on plugin messages (MiniMessage)

combat:
  no-damage-ticks: 0  # hit iframes for match players (vanilla 20); 0 removes the invincibility period

mechanics:
  bow-boost:
    enabled: true
    outside-matches: true
    require-punch: false
    self-damage-multiplier: 1.0
  shield-stun:
    enabled: true
    outside-matches: true
    window-ticks: 2
    launch-height: 0.8
    max-charge: 0.848
```

## Building from source

```
git clone https://github.com/kagian2/cookieduels
cd cookieduels
./gradlew build        # jar in build/libs/
./gradlew runServer    # local Paper 1.21.11 test server
```

## License

MIT
