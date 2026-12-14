# Omnipotence

A Paper **1.21.11** server plugin. An operator runs `/omni start` and a random online player becomes **Omnipotent** — permanently, until someone kills them with the **Omnipotent Killer**. They get **375 powers in 17 types**: Forms (transformations), Abilities (handy always-on gifts like auto-smelt, vein miner, double jump), Destruction, Elements, Telekinesis, Movement, Summons, Reality & Time, Mind, Divine, Cosmic, Necromancy & Blood, Nature & Beasts, Shadow, Arcane, Chaos & Tricks and Weapon Master.

## Getting it
Every push to `main` is built by GitHub Actions. From the newest **Release** download:
- `Omnipotence-1.0.0.jar` → your server's `plugins` folder, then restart.
- `Omnipotence-ResourcePack.zip` → you don't need to do anything, the plugin sends it to players when they join (power icons, rainbow Killer, Scepter, tooltips).
- `Omnipotence-ChromaGlint-Optional.zip` → optional, put it in your own `resourcepacks` folder to make **every** enchant glint rainbow.

## How it plays
1. `/omni start` (or `/omni start <player>`) — someone becomes the god, with a halo, wings and a rainbow sigil that everyone else can see (the god can't, so it never blocks their view).
2. **The Scepter**: right-click opens the power menu (every power listed with its icon, name and what it does). Pick a power and put it in one of your **8 slots**.
3. Hold the Scepter and press **F** for **Power Mode**: your hotbar turns into your 8 powers. Press **1–8** to fire them instantly (cooldowns show on the icons). **F** again gives your hotbar back.
4. Everyone else: `/omni tracker` for a compass that hunts the god, and `/omni trials` to work toward forging the Killer.
5. Finish the trials → craft the **Godslayer Sigil** (only one per god):
   ```
   Netherite Ingot | Nether Star      | Netherite Ingot
   Echo Shard      | Heart of the Sea | Echo Shard
   Netherite Ingot | Totem of Undying | Netherite Ingot
   ```
6. Smithing Table: **Sigil + any weapon + Nether Star** → the **Omnipotent Killer** (cycling rainbow color + sparkles with the pack).
7. Kill the god with it and their power **shatters**: every player gets one random power.

## Commands
| Command | What it does |
|---|---|
| `/omni start [player]` | Make someone Omnipotent (op) |
| `/omni stop` | End it (op) |
| `/omni status` | Who is the god |
| `/omni powers` | Power menu (god only) |
| `/omni tracker` | Compass pointing at the god |
| `/omni list [category]` | List every power |
| `/omni trials` | Trials + recipe |
| `/omni killer` | Pick a Killer ability |
| `/omni shards` | Who got which power after the shatter |
| `/omni reset` | Remove everything, including shards (op) |
| `/omni give <scepter\|sigil\|killer> [player]` | Testing items (op) |
| `/omni completetrials <player>` | Testing (op) |
| `/omni reload` | Reload config (op) |

Everything (blast size `power-scale`, `max-explosion-size`, block destruction, the aura, extra effects, the resource pack, trials, damage numbers, disabled powers) is in `config.yml`.

## Making changes to the icons
`tools/make_pack.py` draws an icon for every power by reading the Java source, so new powers get icons automatically. GitHub Actions runs it on every build.
