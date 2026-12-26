# End-to-end (in-game) tests — plugwright spike

This is a spike using [plugwright](https://github.com/Drownek/plugwright) to verify Challenges
**in a real running server** — something the JUnit/MockBukkit unit tests can't do. Plugwright boots
a real Paper server, loads the plugins, and drives a headless [Mineflayer](https://github.com/PrismarineJS/mineflayer)
bot that runs commands and clicks GUIs, then asserts on what the bot sees.

It is a **separate Gradle sidecar** — it does not touch the Maven build. It deploys *prebuilt* jars:

- **BentoBox 3.26.0** and **BSkyBlock 1.21.1** are downloaded (cached in `.deps/`).
- The **Challenges** jar is built from this checkout with the Maven wrapper.
- `src/test/fixtures/` holds challenges for the tests, which are placed in the BentoBox database, and
  a BSkyBlock config that turns the nether and end off.

The server runs Minecraft **26.1.2**, the newest version that Mineflayer supports.

> **Gotcha that cost most of the spike:** BentoBox *addons* (BSkyBlock, Challenges) must be staged
> into `plugins/BentoBox/addons/`, **not** `plugins/`. In `plugins/` they load as bare Paper plugins
> and never register as gamemodes, so no `bskyblock_world` is created and every `/island`,
> `/bsbadmin`, `/challenges` command comes back "Unknown". See `build.gradle.kts`.

## Running locally

```bash
# Needs Java 25+ and Node 22+. Port 25565 must be free.
cd e2e
JAVA_HOME=/path/to/jdk-25 ./gradlew plugwrightTest

# Only some of the tests
./gradlew plugwrightTest -PtestNames="#462,#461"

# add PLUGWRIGHT_DEBUG=1 to see every message the bot receives
```

The first run downloads Paper and the plugin jars; later runs reuse them (`run/server.jar`, `.deps/`).
A full run takes about a minute.

> After changing `minecraftVersion`, delete `run/server.jar`, `run/cache`, `run/libraries` and
> `run/versions`. Plugwright keeps using the old server otherwise.

## What the tests cover

### `src/test/e2e/challenges.spec.ts`

- **`bot can interact with the server`** — smoke test: bot joins Paper, ops, runs a command,
  receives the reply. Proves the whole stack (BentoBox + BSkyBlock + Challenges) loads
  and is drivable.
- **`wiping the challenges asks for confirmation in a dialog (#329)`** — opens the Challenges admin
  GUI, clicks "Challenge Wipe", and asserts that the server shows the bot a confirmation dialog.
- **`open-anywhere setting toggles in the admin settings GUI (#349)`** — opens admin → Settings,
  finds the new "Open GUI Anywhere" (Elytra) toggle, clicks it and asserts the Enabled/Disabled
  lore flips, then clicks again to restore it. Proves the full config → Settings → panel button →
  click-handler → saveSettings chain works on a live server.
- **`include-undeployed setting toggles in the admin settings GUI (#179)`** — same live toggle check
  for the "Include Undeployed Challenges" (Barrel) button that now ships in config.yml.

Both toggle tests are self-restoring (they read the current state, flip it, assert, then flip back),
so they don't depend on the persisted run-dir config or the order the tests run in.

### `src/test/e2e/island-requirements.spec.ts`

Each test makes a new island with a new bot, and completes island challenges on it.

- **`required goats are removed when blocks are required too (#462)`** — this used to fail with an error.
- **`required goats stay when the blocks are missing (#462)`**
- **`one mob counts once for an entity tag (#462)`** — one bee is not enough for a challenge that needs
  three arthropods, three bees are.
- **`blocks are not counted twice for several completions (#461)`** — 7 blocks are enough for one
  completion of a challenge that needs 4, and 8 for two.

## Notes / next steps

- In CI this runs via `.github/workflows/e2e.yml` (manual `workflow_dispatch` for now — advisory,
  not a required check).
