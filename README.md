# Omnipotence

A Paper **1.21.11** server plugin. An operator runs `/omni start` and a random online player becomes **Omnipotent** for 10 Minecraft days (changeable with `/omni setdays <days>`). They get a Scepter and a menu of **149 powers** — invincibility, flight, world-ending beams, ripping chunks of the earth out with their mind and throwing them, black holes, meteors, summoning armies, freezing time, and much more.

Only one thing can stop them: the **Omnipotent Killer**.

## Getting the jar
Every push to `main` is built by GitHub Actions. Download `Omnipotence-1.0.0.jar` from the newest **Release**, put it in your server's `plugins` folder and restart.

## How it plays
1. `/omni start` (or `/omni start <player>`) — someone random becomes the god. Everyone sees a boss bar with the time left.
2. **The Omnipotent** holds the *Scepter of Omnipotence*:
   - Right-click: cast the selected power
   - Sneak + right-click: open the power menu (toggle passives, select actives, right-click to ★ favorite, shift-click to cast)
   - Swap hands (F): cycle through favorites
3. **Everyone else** does the trials (`/omni trials`): hit the god, stay near them, survive a divine power, kill a Wither, kill an Elder Guardian, mine Ancient Debris.
4. When a player finishes the trials they can craft the **Godslayer Sigil** (only ONE can ever be crafted per event):
   ```
   Netherite Ingot | Nether Star      | Netherite Ingot
   Echo Shard      | Heart of the Sea | Echo Shard
   Netherite Ingot | Totem of Undying | Netherite Ingot
   ```
5. In a Smithing Table: **Sigil + any weapon (sword, axe, spear, mace, trident, bow, crossbow) + Nether Star** → the **Omnipotent Killer** (rainbow name, glint, rainbow shimmer).
6. The Killer pierces invincibility, deals armor-ignoring bonus damage, stops the god from healing, and has 6 abilities (F to use, Sneak+F to choose): Godpiercer Beam, Divine Tether, Nullify, Divine Dash, Aegis Ward, Hunter's Sight.
7. When the god dies to the Killer, their power **shatters**: every player on the server gets ONE random power from the god.

## Commands
| Command | What it does |
|---|---|
| `/omni start [player]` | Start the event (op) |
| `/omni stop` | End it (op) |
| `/omni setdays <days>` | Change how long the god lasts (op) |
| `/omni status` | Who is the god, time left |
| `/omni powers` | Power menu (god only) |
| `/omni list [category]` | List every power (hover for details) |
| `/omni trials` | Trials + recipe |
| `/omni killer` | Pick a Killer ability |
| `/omni shards` | Who got which power after the shatter |
| `/omni reset` | Remove everything, including shards (op) |
| `/omni give <scepter\|sigil\|killer> [player]` | Testing items (op) |
| `/omni completetrials <player>` | Testing (op) |
| `/omni reload` | Reload config (op) |

Everything (days, destruction on/off, max explosion size, trials, damage numbers, which powers are disabled or never handed out as shards) is in `config.yml`.

> Note: Minecraft can't tint an item's texture without a resource pack, so the Killer's "rainbow" is its animated rainbow particles, rainbow name and enchant glint.
