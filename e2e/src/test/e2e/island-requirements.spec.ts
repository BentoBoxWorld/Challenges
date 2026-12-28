import { expect, test, PlayerWrapper, ServerWrapper } from '@drownek/plugwright';

/*
 * Island challenges, completed by a real player on a real island. The challenges come from
 * ../fixtures, which build.gradle.kts places in the BentoBox database before the server starts.
 *
 * Every test gets a new bot, so it also gets a new island and no completed challenges. The
 * challenges need goats, as the default island comes with a cow of its own.
 */

// Making an island can take a while on a slow machine. The runner reads this before every test.
process.env.TEST_TIMEOUT ??= '90000';

/** Search radius of the challenges, with room to spare. */
const NEARBY = 10;

/**
 * #462: completing a challenge that needs entities AND blocks, and removes the entities, failed
 * with a NullPointerException.
 */
test('required goats are removed when blocks are required too (#462)', async ({ player, server }) => {
  await createIsland(player, server);
  await summon(player, server, 'goat', 2);
  await placeWool(player, server, 5);

  complete(player, 'e2e_goats_and_wool');

  await expect(player).toHaveReceivedMessage('You completed the E2E goats and wool');
  await expect.poll(() => countNearby(player, 'goat')).toBe(0);
});

test('required goats stay when the blocks are missing (#462)', async ({ player, server }) => {
  await createIsland(player, server);
  await summon(player, server, 'goat', 2);
  await placeWool(player, server, 4);

  complete(player, 'e2e_goats_and_wool');

  await expect(player).toHaveReceivedMessage('You still need 1 x');
  await sync(player, server);
  expect(countNearby(player, 'goat')).toBe(2);
});

/**
 * #462: with an entity tag, one mob was counted again for every block position around it.
 * Bees are used as the arthropods, as they do not attack or burn.
 */
test('one mob counts once for an entity tag (#462)', async ({ player, server }) => {
  await createIsland(player, server);
  await summon(player, server, 'bee', 1);

  complete(player, 'e2e_arthropods');
  await expect(player).toHaveReceivedMessage('You still need 2 x');

  await summon(player, server, 'bee', 2, 3);
  complete(player, 'e2e_arthropods');
  await expect(player).toHaveReceivedMessage('You completed the E2E arthropods');
});

/**
 * #461: when completing several times at once, blocks were counted one too high, so 7 blocks were
 * enough for two completions of a challenge that needs 4.
 */
test('blocks are not counted twice for several completions (#461)', async ({ player, server }) => {
  await createIsland(player, server);
  await placeWool(player, server, 7);

  complete(player, 'e2e_wool', 5);
  await expect(player).toHaveReceivedMessage('You completed the E2E wool');
  await sync(player, server);
  await expect(player).not.toHaveReceivedMessage('You repeated the E2E wool');

  await placeWool(player, server, 8);
  complete(player, 'e2e_wool', 5);
  await expect(player).toHaveReceivedMessage(/You repeated the E2E wool\s+challenge 2 times/);
});

/** Creates the default island and waits until the bot stands on it. */
async function createIsland(player: PlayerWrapper, server: ServerWrapper): Promise<void> {
  player.chat('/island create default');
  // The position is no help here: the first island is at 0,0, close to where the bot joined.
  await expect(player).toHaveReceivedMessage('Now entering your island', { timeout: 60000 });
  await sync(player, server);
  await expect.poll(() => player.bot.entity.onGround).toBe(true);
}

function complete(player: PlayerWrapper, challenge: string, times = 1): void {
  player.chat(`/island challenges complete ${challenge} ${times}`);
}

/** Waits for a message that is sent after everything the server sent before. */
async function sync(player: PlayerWrapper, server: ServerWrapper): Promise<void> {
  const marker = `sync-${Date.now()}`;
  server.execute(`tellraw ${player.username} "${marker}"`);
  await expect(player).toHaveReceivedMessage(marker);
}

/** Counts the entities that the bot itself sees near it. */
function countNearby(player: PlayerWrapper, type: string): number {
  const { entity, entities } = player.bot;
  return Object.values(entities)
    .filter(e => e.name === type && e.position.distanceTo(entity.position) <= NEARBY).length;
}

/** Summons entities that do not move, and waits until the bot sees them. */
async function summon(player: PlayerWrapper, server: ServerWrapper, type: string, count: number,
  expected = count): Promise<void> {
  for (let i = 0; i < count; i++) {
    server.execute(`execute at ${player.username} run summon ${type} ~1 ~1 ~ {NoAI:1b,Silent:1b,Invulnerable:1b}`);
  }
  await expect.poll(() => countNearby(player, type)).toBe(expected);
}

/** Places lime wool above the bot, and waits until the bot sees it. */
async function placeWool(player: PlayerWrapper, server: ServerWrapper, count: number): Promise<void> {
  const feet = player.bot.entity.position.floored();
  // Rows of four, to stay inside the search radius
  const positions = Array.from({ length: count }, (_, i) => feet.offset((i % 4) - 2, 3, Math.floor(i / 4)));
  for (const { x, y, z } of positions) {
    server.execute(`execute at ${player.username} run setblock ${x} ${y} ${z} lime_wool`);
  }
  await expect.poll(() => positions.filter(at => player.bot.blockAt(at)?.name === 'lime_wool').length).toBe(count);
}
