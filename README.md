# OverMind

A Fabric mod for **Minecraft 26.2** (Java 25) where you talk in plain English in chat and your own character does it \u2014 vanilla survival, no cheats, no server commands, no OP needed. Built for singleplayer and real servers (as long as they allow automation mods).

Pally here \u2014 this is the v1 build.

## What it does (v1)

- You chat privately with your companion (chat is intercepted while OverMind is on) and it drives your character: **gathers, crafts, smelts, builds, eats, fights back, opens chests, recovers dropped stuff, undoes its last build**.
- Checks the inventory first, gathers what's missing (logs -> planks -> sticks -> crafting table -> wooden/stone/iron tools), crafts what it lacks, places a crafting table/furnace when needed, then builds.
- Big jobs ("build me a house") show the plan in chat first and wait for your **yes**. Orders stack: `"get 32 iron, then build a house"`.
- Looks after itself: eats when hungry, fights back when attacked (best weapon it has), picks up drops.
- Death: remembers where it died and what it had, and after respawn walks back to pick its stuff up.
- Fair play: only reads loaded chunks (no x-ray, no commands). Baritone is used for long-distance pathfinding/mining when installed (it's required).
- Memory across sessions: conversation, your names, bases, notes, the "why" log, last build (for undo) \u2014 saved to `config/overmind/overmind.json`.
- HUD: hidden by default; `/om hud` or the H key shows a small panel (companion, state, current task, step, queue, brain) top-left. A green tick (active) / amber pause mark (paused) sits top-right whenever OverMind is on.

## Brain

Two providers, both built in:

- **OpenRouter (default)** \u2014 you paste an OpenRouter API key (from <https://openrouter.ai>) in `/om config`. Default base URL `https://openrouter.ai/api/v1`, default model `z-ai/glm-5.3:free` (free, $0, tool calling + structured output, 1M context). In `/om config`, the "Next free model" button cycles the free $0 fallbacks: `particle-ai/particle-1:free`, `nvidia/nemotron-3.5-super-vl:free`, `openrouter/free` (also the default `z-ai/glm-5.3:free`).
- **Local model** \u2014 Ollama-style URL (`http://localhost:11434`, or an OpenAI-compatible `.../v1` URL) and model name, set in `/om config`.

With no key/model configured, OverMind still works offline with its built-in English order parser and canned banter.

## Controls and commands

- `/om` \u2014 turn OverMind on/off. Chat becomes private to it while on.
- `P` \u2014 pause/resume (rebindable in Minecraft Controls under OverMind). Moving the mouse/WASD while idle also pauses immediately.
- `/om continue` (or just say "continue" in private chat) \u2014 resume after a pause.
- `/om stop` \u2014 cancel the current job and clear the queue.
- `/om status` \u2014 what it's doing / queue / brain.
- `/om explain` \u2014 why it did the last thing (plus the last confirmed plan).
- `/om undo` \u2014 roll back the last build from its recorded blocks.
- `/om hud` \u2014 toggle the HUD panel. `H` is the rebindable key for the same.
- `/om config` \u2014 in-game settings screen (brain, key, model + free model cycler, names, HUD, voice, web hints, auto-eat, fight back).
- `/om help` \u2014 command list.
- No come/follow commands in v1.

## Install

1. Minecraft **26.2** with **Fabric Loader 0.20.x** and **Java 25**.
2. Put these jars in your `mods/` folder:
   - `fabric-api-0.161.2+26.2` (required)
   - `baritone-api-fabric-1.19.0.jar` (required \u2014 <https://github.com/cabaletta/baritone/releases/tag/v1.19.0>)
   - `modmenu-20.0.4` and/or `cloth-config-fabric-26.2.171` (optional \u2014 Mod Menu button + Cloth Config screen)
   - the OverMind jar from the latest build release
3. Launch, pick your names on the first screen, press `P`/`/om` to turn it on, and type orders in chat:
   - `get 16 logs` \u00b7 `craft a furnace` \u00b7 `smelt 8 iron` \u00b7 `build a house` \u00b7 `take 4 iron_ingot from the chest` \u00b7 `undo`

## Building

```
# Baritone API jar is required at compile time
mkdir -p libs
curl -fsSL -o libs/baritone-api-fabric-1.19.0.jar \
  https://github.com/cabaletta/baritone/releases/download/v1.19.0/baritone-api-fabric-1.19.0.jar
gradle build            # jar in build/libs/
```

GitHub Actions builds every push and runs a headless client gametest (`runProductionClientGameTest` under Xvfb + software OpenGL, recorded with ffmpeg) that plays the survival loop: collect wood -> crafting table + furnace -> small wooden house, taking screenshots.

## Publishing (Modrinth / CurseForge)

Tagging `v*` runs `.github/workflows/release.yml`. Add these repository secrets to enable the uploads (each upload skips itself when its secret is missing):

| Secret | What it is |
|---|---|
| `MODRINTH_TOKEN` | Modrinth API token (Account settings -> Personal access tokens) |
| `MODRINTH_PROJECT_ID` | the project's slug/id on Modrinth |
| `CURSEFORGE_TOKEN` | CurseForge for Authors API key (`X-Api-Token`) |
| `CURSEFORGE_PROJECT_ID` | numeric project id on CurseForge |

Then `git tag v1.0.0 && git push origin v1.0.0`.

## Layout

- `src/main/java/com/ace/overmind/` \u2014 mod source (`ai`, `api`, `chat`, `command`, `config`, `data`, `hud`, `manager`, `memory`, `service`, `client`, `client/gui`, `util`)
- `src/gametest/java/...` \u2014 client gametest (headless survival run)
- `.github/workflows/` \u2014 build + client gametest, and release (Modrinth/CurseForge)

## License

MIT (see `LICENSE`). Not affiliated with Mojang, Microsoft, OpenRouter or Baritone.
