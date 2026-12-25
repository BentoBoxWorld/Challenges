package world.bentobox.challenges.managers;


import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Statistic;
import org.bukkit.World;
import org.bukkit.entity.EntityType;
import org.eclipse.jdt.annotation.NonNull;
import org.eclipse.jdt.annotation.Nullable;

import world.bentobox.bentobox.api.logs.LogEntry;
import world.bentobox.bentobox.api.user.User;
import world.bentobox.bentobox.database.Database;
import world.bentobox.bentobox.database.objects.Island;
import world.bentobox.bentobox.managers.IslandWorldManager;
import world.bentobox.bentobox.util.Util;
import world.bentobox.challenges.ChallengesAddon;
import world.bentobox.challenges.config.Settings;
import world.bentobox.challenges.database.object.Challenge;
import world.bentobox.challenges.database.object.ChallengeLevel;
import world.bentobox.challenges.database.object.ChallengesPlayerData;
import world.bentobox.challenges.database.object.requirements.Requirements;
import world.bentobox.challenges.events.ChallengeCompletedEvent;
import world.bentobox.challenges.events.ChallengeResetAllEvent;
import world.bentobox.challenges.events.ChallengeResetEvent;
import world.bentobox.challenges.events.LevelCompletedEvent;
import world.bentobox.challenges.utils.Constants;
import world.bentobox.challenges.utils.LevelStatus;
import world.bentobox.challenges.utils.Utils;


/**
 * This class manages challenges. It allows access to all data that is stored to database.
 * It also provides information about challenge level status for each user.
 */
public class ChallengesManager
{
    // ---------------------------------------------------------------------
    // Section: Variables
    // ---------------------------------------------------------------------

    /**
     * This config object stores structures for challenge objects.
     */
    private final Database<Challenge> challengeDatabase;

    /**
     * This config object stores structures for challenge level objects.
     */
    private final Database<ChallengeLevel> levelDatabase;

    /**
     * This database allows accessing player challenge data.
     */
    private final Database<ChallengesPlayerData> playersDatabase;

    /**
     * This is local cache that links challenge unique id with challenge object.
     */
    private final Map<String, Challenge> challengeCacheData;

    /**
     * This is local cache that links level unique id with level object.
     */
    private final Map<String, ChallengeLevel> levelCacheData;

    /**
     * This is local cache that links UUID with corresponding player challenge data.
     */
    private final Map<String, ChallengesPlayerData> playerCacheData;

    /**
     * This variable allows accessing ChallengesAddon.
     */
    private final ChallengesAddon addon;

    /**
     * This variable allows accessing ChallengesAddon settings.
     */
    private final Settings settings;

    /**
     * Island world manager allows detecting which world refers to which gamemode addon.
     */
    private final IslandWorldManager islandWorldManager;


    // ---------------------------------------------------------------------
    // Section: Constants
    // ---------------------------------------------------------------------


    /**
     * String for free Challenge Level.
     */
    public static final String FREE = "";
    public static final String USER_ID = "user-id";
    public static final String CHALLENGE_ID = "challenge-id";
    public static final String ADMIN_ID = "admin-id";
    public static final String RESET = "RESET";


    // ---------------------------------------------------------------------
    // Section: Comparators
    // ---------------------------------------------------------------------


    /**
     * This comparator orders challenges by their level, order and name.
     */
    private final Comparator<Challenge> challengeComparator = (o1, o2) -> {
        // Get the levels
        ChallengeLevel o1Level = this.getLevel(o1.getLevel());
        ChallengeLevel o2Level = this.getLevel(o2.getLevel());

        // Handle null levels consistently
        if (o1Level == null && o2Level == null) {
            // Both levels are null, compare by order
            return Integer.compare(o1.getOrder(), o2.getOrder());
        } else if (o1Level == null) {
            // If o1 level is null, it should be ordered lower
            return -1;
        } else if (o2Level == null) {
            // If o2 level is null, it should be ordered lower
            return 1;
        }

        // If both levels are non-null, compare their orders
        int levelComparison = Integer.compare(o1Level.getOrder(), o2Level.getOrder());

        // If levels are the same, compare by challenge order
        if (levelComparison == 0) {
            return Integer.compare(o1.getOrder(), o2.getOrder());
        }

        // Return the level comparison result
        return levelComparison;
    };



    // ---------------------------------------------------------------------
    // Section: Constructor
    // ---------------------------------------------------------------------


    /**
     * Initial constructor. Inits and loads all data.
     * @param addon challenges addon.
     */
    public ChallengesManager(ChallengesAddon addon)
    {
        this.addon = addon;
        this.islandWorldManager = addon.getPlugin().getIWM();

        this.settings = addon.getChallengesSettings();

        // Set up the configs
        this.challengeDatabase = new Database<>(addon, Challenge.class);
        this.levelDatabase = new Database<>(addon, ChallengeLevel.class);
        // playersDatabase is where all the player history will be stored
        this.playersDatabase = new Database<>(addon, ChallengesPlayerData.class);

        // Init all cache objects.
        this.challengeCacheData = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        this.levelCacheData = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        this.playerCacheData = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

        this.load();
    }


    // ---------------------------------------------------------------------
    // Section: Loading and storing methods
    // ---------------------------------------------------------------------


    /**
     * Clear and reload all challenges
     */
    public void load()
    {
        this.addon.log("Loading challenges...");
        this.challengeCacheData.clear();
        this.levelCacheData.clear();

        if (!this.playerCacheData.isEmpty())
        {
            // store player data before cleaning.
            this.savePlayersData();
        }

        this.playerCacheData.clear();
        this.loadAndValidate();
    }


    /**
     * This method loads and validates all challenges and levels.
     */
    private void loadAndValidate()
    {
        this.challengeDatabase.loadObjects().forEach(this::loadChallenge);
        this.levelDatabase.loadObjects().forEach(this::loadLevel);
        // this validate challenge levels
        this.validateChallenges();
    }


    /**
     * Reload database. This method keeps cache memory.
     */
    public void reload()
    {
        this.addon.log("Reloading challenges...");
        if (!this.playerCacheData.isEmpty())
        {
            // store player data before cleaning.
            this.savePlayersData();
        }

        this.loadAndValidate();
    }


    /**
     * Load challenge silently. Used when loading.
     *
     * @param challenge Challenge that must be loaded.
     */
    private void loadChallenge(@NonNull Challenge challenge)
    {
        this.loadChallenge(challenge, null, true, null, true);
    }


    /**
     * Load the challenge.
     *
     * @param challenge - challenge
     * @param overwrite - true if previous challenge should be overwritten
     * @param user - user making the request
     * @param silent - if true, no messages are sent to user
     * @return - true if imported
     */
    public boolean loadChallenge(@Nullable Challenge challenge,
        World world,
        boolean overwrite,
        User user,
        boolean silent)
    {
        // This may happen if database somehow failed to load challenge and return
        // null as input.
        if (challenge == null)
        {
            if (!silent)
            {
                Utils.sendMessage(user,
                    world,
                    Constants.LOAD_ERROR,
                    Constants.PARAMETER_VALUE, "NULL");
            }

            return false;
        }

        if (!challenge.isValid())
        {
            if (!silent)
            {
                Utils.sendMessage(user,
                    world,
                    Constants.ERRORS + "invalid-challenge",
                    Constants.PARAMETER_CHALLENGE, challenge.getUniqueId());
            }

            this.addon.logWarning("Data for challenge `" + challenge.getUniqueId() + "` is not valid. It could be NULL element in item-stack!");

            // Load the challenge but set it as "undeployed"
            challenge.setDeployed(false);
        }

        if (this.challengeCacheData.containsKey(challenge.getUniqueId()))
        {
            if (!overwrite)
            {
                if (!silent)
                {
                    Utils.sendMessage(user,
                        world,
                        Constants.MESSAGES + "load-skipping",
                        Constants.PARAMETER_VALUE, challenge.getFriendlyName());
                }

                return false;
            }
            else
            {
                if (!silent)
                {
                    Utils.sendMessage(user,
                        world,
                        Constants.MESSAGES + "load-overwriting",
                        Constants.PARAMETER_VALUE, challenge.getFriendlyName());
                }
            }
        }
        else
        {
            if (!silent)
            {
                Utils.sendMessage(user,
                    world,
                    Constants.MESSAGES + "load-add",
                    Constants.PARAMETER_VALUE, challenge.getFriendlyName());
            }
        }

        this.challengeCacheData.put(challenge.getUniqueId(), challenge);
        return true;
    }


    /**
     * Store a challenge level
     *
     * @param level the challenge level
     */
    private void loadLevel(@NonNull ChallengeLevel level)
    {
        this.loadLevel(level, null, true, null, true);
    }


    /**
     * This method loads given level into local cache. It provides functionality to overwrite local
     * value with new one, and send message to given user.
     *
     * @param level of type ChallengeLevel that must be loaded in local cache.
     * @param overwrite of type boolean that indicate if local element must be overwritten.
     * @param user of type User who will receive messages.
     * @param silent of type boolean that indicate if message to user must be sent.
     * @return boolean that indicate about load status.
     */
    public boolean loadLevel(@Nullable ChallengeLevel level,
            World world,
            boolean overwrite,
            User user,
            boolean silent)
    {
        // This may happen if database somehow failed to load challenge and return
        // null as input.
        if (level == null)
        {
            if (!silent)
            {
                Utils.sendMessage(user,
                    world,
                    Constants.LOAD_ERROR,
                    Constants.PARAMETER_VALUE, "NULL");
            }

            return false;
        }

        if (!level.isValid())
        {
            if (!silent)
            {
                Utils.sendMessage(user,
                    world,
                    Constants.ERRORS + "invalid-level",
                    "[level]", level.getUniqueId());
            }

            this.addon.logWarning("Data for level `" + level.getUniqueId() + "` is not valid. It could be NULL element in item-stack!");
            return false;
        }

        if (!this.isValidLevel(level))
        {
            if (user != null)
            {
                Utils.sendMessage(user,
                    world,
                    Constants.LOAD_ERROR,
                    Constants.PARAMETER_VALUE, level.getFriendlyName());
            }
            else
            {
                this.addon.logError("Challenge Level '" + level.getUniqueId() + "' is not valid and skipped");
            }

            return false;
        }

        if (this.levelCacheData.containsKey(level.getUniqueId()))
        {
            if (!overwrite)
            {
                if (!silent)
                {
                    Utils.sendMessage(user,
                        world,
                        Constants.MESSAGES + "load-skipping",
                        Constants.PARAMETER_VALUE, level.getFriendlyName());
                }

                return false;
            }
            else
            {
                if (!silent)
                {
                    Utils.sendMessage(user,
                        world,
                        Constants.MESSAGES + "load-overwriting",
                        Constants.PARAMETER_VALUE, level.getFriendlyName());
                }
            }
        }
        else
        {
            if (!silent)
            {
                Utils.sendMessage(user,
                    world,
                    Constants.MESSAGES + "load-add",
                    Constants.PARAMETER_VALUE, level.getFriendlyName());
            }
        }

        this.levelCacheData.put(level.getUniqueId(), level);
        return true;
    }


    /**
     * This method removes given player from cache data.
     *
     * @param playerID player ID which cache data must be removed.
     */
    public void removeFromCache(UUID playerID)
    {
// Remove due possible issues with saving... (#246)

        this.savePlayerData(playerID.toString());

        // TODO: It would be necessary to remove also data, if they stores islands.
        // Unfortunately, I do not know all worlds. Checking everything would be bad. Probably, I could
        // add extra map that links players with their cached island data?
    }


    // ---------------------------------------------------------------------
    // Section: Other storing related methods
    // ---------------------------------------------------------------------


    /**
     * This method iterates through all challenges that is loaded from database and removes levels
     * that are not found.
     */
    private void validateChallenges()
    {
        this.challengeCacheData.values().forEach(challenge -> {
            if (!this.isValidChallenge(challenge))
            {
                // If challenge's level is not found, then set it as free challenge.
                challenge.setLevel(FREE);
                this.addon.logWarning("Challenge's " + challenge.getUniqueId() + " level was not found in the database. " +
                        "To avoid any errors with missing level, challenge was added to the FREE level!");
            }
        });
    }


    /**
     * This method checks if given challenge's level exists in local cache or database.
     * @param challenge that must be validated
     * @return true ir challenge's level exists, otherwise false.
     */
    private boolean isValidChallenge(@NonNull Challenge challenge)
    {
        if (challenge.getLevel().equals(FREE) || this.getLevel(challenge.getLevel()) != null)
        {
            return true;
        }
        else
        {
            this.addon.logError("Cannot find " + challenge.getUniqueId() + " challenge's level " + challenge.getLevel() + " in database.");
            return false;
        }
    }


    /**
     * This method checks if given level all challenges exists in local cache or database.
     * It also checks if world where level must operate exists.
     * @param level that must be validated
     * @return true ir level is valid, otherwise false.
     */
    private boolean isValidLevel(@NonNull ChallengeLevel level)
    {
        if (!this.islandWorldManager.inWorld(Bukkit.getWorld(level.getWorld())))
        {
            return false;
        }

        for (String uniqueID : level.getChallenges())
        {
            if (!this.challengeCacheData.containsKey(uniqueID))
            {
                if (!this.challengeDatabase.objectExists(uniqueID) ||
                    !this.loadChallenge(this.challengeDatabase.loadObject(uniqueID), Bukkit.getWorld(level.getWorld()), false, null, true))
                {
                    this.addon.logError("Cannot find " + uniqueID + " challenge for " + level.getUniqueId());
                    return false;
                }
            }
        }

        return true;
    }


    /**
     * Load player/island from database into the cache or create new player/island data
     *
     * @param uniqueID - uniqueID to add
     */
    private void addPlayerData(@NonNull String uniqueID)
    {
        if (this.playerCacheData.containsKey(uniqueID))
        {
            return;
        }

        // The player is not in the cache
        // Check if the player exists in the database

        if (this.playersDatabase.objectExists(uniqueID))
        {
            // Load player from database
            ChallengesPlayerData data = this.playersDatabase.loadObject(uniqueID);
            // Store in cache

            if (data != null)
            {
                this.playerCacheData.put(uniqueID, data);
            }
            else
            {
                this.addon.logError("Could not load NULL player data object.");
            }
        }
        else
        {
            // Create the player data
            ChallengesPlayerData pd = new ChallengesPlayerData(uniqueID);
            this.playersDatabase.saveObjectAsync(pd);
            // Add to cache
            this.playerCacheData.put(uniqueID, pd);
        }
    }

    // ---------------------------------------------------------------------
    // Section: Wipe data
    // ---------------------------------------------------------------------


    /**
     * This method removes all challenges addon data from Database.
     * @param complete Remove also user data.
     * @param name Name of the GameMode.
     */
    public void wipeDatabase(boolean complete, String name)
    {
        this.wipeLevels(name);
        this.wipeChallenges(name);

        if (complete)
        {
            this.wipePlayers(name);
        }
    }


    /**
     * This method removes all challenges addon data from Database.
     * @param name Name of the GameMode.
     */
    public void wipeDatabase(String name)
    {
        this.wipeDatabase(false, name);
    }


    /**
     * This method collects all data from levels database and removes them.
     * Also clears levels cache data.
     */
    private void wipeLevels(String gamemode)
    {
        List<ChallengeLevel> levelList = this.levelDatabase.loadObjects();

        levelList.stream().
            filter(level -> level.getUniqueId().startsWith(gamemode.toLowerCase()) ||
                level.getUniqueId().startsWith(gamemode)).
            forEach(level -> {
                this.levelDatabase.deleteID(level.getUniqueId());
                this.levelCacheData.remove(level.getUniqueId());
            });
    }


    /**
     * This method collects all data from challenges database and removes them.
     * Also clears challenges cache data.
     */
    private void wipeChallenges(String gamemode)
    {
        List<Challenge> challengeList = this.challengeDatabase.loadObjects();

        challengeList.stream().
            filter(challenge -> challenge.getUniqueId().startsWith(gamemode.toLowerCase()) ||
                challenge.getUniqueId().startsWith(gamemode)).
            forEach(challenge -> {
                this.challengeDatabase.deleteID(challenge.getUniqueId());
                this.challengeCacheData.remove(challenge.getUniqueId());
            });
    }


    /**
     * This method collects all data from players database and removes them.
     * Also clears players cache data.
     */
    public void wipePlayers(String gamemode)
    {
        this.playerCacheData.clear();

        List<ChallengesPlayerData> playerDataList = this.playersDatabase.loadObjects();
        playerDataList.forEach(playerData -> {
            playerData.reset(gamemode);
            this.playersDatabase.saveObjectAsync(playerData);
        });
    }


    // ---------------------------------------------------------------------
    // Section: Wipe data
    // ---------------------------------------------------------------------


    /**
     * This method migrated all challenges addon data from worldName to addonID formant.
     */
    public void migrateDatabase(User user, World world)
    {
        world = Util.getWorld(world);
        if (world == null) {
            this.addon.logError("No such world!");
            return;
        }
        
        if (user.isPlayer())
        {
            Utils.sendMessage(user,
                world,
                Constants.MESSAGES + "migrate-start");
        }
        else
        {
            this.addon.log("Starting migration to new data format.");
        }

        boolean challenges = this.migrateChallenges(world);
        boolean levels = this.migrateLevels(world);

        if (challenges || levels)
        {
            this.migratePlayers(world);

            if (user.isPlayer())
            {
                Utils.sendMessage(user,
                    world,
                    Constants.MESSAGES + "migrate-end");
            }
            else
            {
                this.addon.log("Migration to new data format completed.");
            }
        }
        else
        {
            if (user.isPlayer())
            {
                Utils.sendMessage(user,
                    world,
                    Constants.MESSAGES + "migrate-not");
            }
            else
            {
                this.addon.log("All data is valid. Migration is not necessary.");
            }
        }
    }


    /**
     * This method collects all data from levels database and migrates them.
     */
    private boolean migrateLevels(World world)
    {
        String addonName = Utils.getGameMode(world);

        if (addonName == null || addonName.equalsIgnoreCase(world.getName()))
        {
            return false;
        }

        boolean updated = false;
        List<ChallengeLevel> levelList = this.levelDatabase.loadObjects();
        for (ChallengeLevel level : levelList)
        {
            if (level.getUniqueId().regionMatches(true, 0, world.getName() + "_", 0, world.getName().length() + 1))
            {
                this.levelDatabase.deleteID(level.getUniqueId());
                this.levelCacheData.remove(level.getUniqueId());

                level.setUniqueId(
                        addonName + level.getUniqueId().substring(world.getName().length()));

                Set<String> challengesID = new HashSet<>(level.getChallenges());
                level.getChallenges().clear();

                challengesID.forEach(challenge ->
                level.getChallenges().add(addonName + challenge.substring(world.getName().length())));

                this.levelDatabase.saveObjectAsync(level);
                this.levelCacheData.put(level.getUniqueId(), level);

                updated = true;
            }
        }

        return updated;
    }


    /**
     * This method collects all data from challenges database and migrates them.
     */
    private boolean migrateChallenges(World world)
    {
        String addonName = Utils.getGameMode(world);

        if (addonName == null || addonName.equalsIgnoreCase(world.getName()))
        {
            return false;
        }

        boolean updated = false;

        List<Challenge> challengeList = this.challengeDatabase.loadObjects();

        for (Challenge challenge : challengeList)
        {
            if (challenge.getUniqueId().regionMatches(true, 0, world.getName() + "_", 0, world.getName().length() + 1))
            {
                this.challengeDatabase.deleteID(challenge.getUniqueId());
                this.challengeCacheData.remove(challenge.getUniqueId());

                challenge.setUniqueId(addonName + challenge.getUniqueId().substring(world.getName().length()));

                if (!challenge.getLevel().equals(FREE))
                {
                    challenge.setLevel(addonName + challenge.getLevel().substring(world.getName().length()));
                }

                updated = true;

                this.challengeDatabase.saveObjectAsync(challenge);
                this.challengeCacheData.put(challenge.getUniqueId(), challenge);
            }
        }

        return updated;
    }


    /**
     * This method collects all data from players database and migrates them.
     */
    private void migratePlayers(World world)
    {
        String addonName = Utils.getGameMode(world);

        if (addonName == null || addonName.equalsIgnoreCase(world.getName()))
        {
            return;
        }

        List<ChallengesPlayerData> playerDataList = this.playersDatabase.loadObjects();

        playerDataList.forEach(playerData -> {
            Set<String> levelsDone = new TreeSet<>(playerData.getLevelsDone());
            levelsDone.forEach(level -> {
                if (level.regionMatches(true, 0, world.getName() + "_", 0, world.getName().length() + 1))
                {
                    playerData.getLevelsDone().remove(level);
                    playerData.getLevelsDone().add(addonName + level.substring(world.getName().length()));
                }
            });

            Map<String, Integer> challengeStatus = new TreeMap<>(playerData.getChallengeStatus());
            challengeStatus.forEach((challenge, count) -> {
                if (challenge.regionMatches(true, 0, world.getName() + "_", 0, world.getName().length() + 1))
                {
                    playerData.getChallengeStatus().remove(challenge);
                    playerData.getChallengeStatus().put(addonName + challenge.substring(world.getName().length()), count);
                }
            });

            Map<String, Long> challengeTimestamp = new TreeMap<>(playerData.getChallengesTimestamp());
            challengeTimestamp.forEach((challenge, timestamp) -> {
                if (challenge.regionMatches(true, 0, world.getName() + "_", 0, world.getName().length() + 1))
                {
                    playerData.getChallengesTimestamp().remove(challenge);
                    playerData.getChallengesTimestamp().put(addonName + challenge.substring(world.getName().length()), timestamp);
                }
            });

            this.playersDatabase.saveObjectAsync(playerData);
        });
    }


    // ---------------------------------------------------------------------
    // Section: Saving methods
    // ---------------------------------------------------------------------


    /**
     * This method init all cached object saving to database.
     */
    public void save()
    {
        // Challenges and Levels are saved on modifications only to avoid issues with
        // NULL's in data after interrupting server while in saving stage.

        this.savePlayersData();
    }


    /**
     * This method saves all challenges to database.
     */
    public void saveChallenges()
    {
        this.challengeCacheData.values().forEach(this::saveChallenge);
    }


    /**
     * This method saves given challenge object to database.
     * @param challenge object that must be saved
     */
    public void saveChallenge(Challenge challenge)
    {
        this.challengeDatabase.saveObjectAsync(challenge);
    }


    /**
     * This method saves all levels to database.
     */
    public void saveLevels()
    {
        this.levelCacheData.values().forEach(this::saveLevel);
    }


    /**
     * This method saves given level into database.
     * @param level object that must be saved
     */
    public void saveLevel(ChallengeLevel level)
    {
        this.levelDatabase.saveObjectAsync(level);
    }


    /**
     * This method saves all players/islands to database.
     */
    private void savePlayersData()
    {
        this.playerCacheData.values().forEach(this.playersDatabase::saveObjectAsync);
    }


    /**
     * Reads every player/island data record from the database. This can be slow, so call it
     * off the main thread.
     * @return all stored player data
     */
    public List<ChallengesPlayerData> loadAllPlayerData()
    {
        return this.playersDatabase.loadObjects();
    }


    /**
     * @return a copy of the player/island data currently held in memory, by unique id
     */
    public Map<String, ChallengesPlayerData> getCachedPlayerData()
    {
        Map<String, ChallengesPlayerData> copy = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        copy.putAll(this.playerCacheData);
        return copy;
    }


    /**
     * This method saves player/island with given UUID.
     * @param uniqueID user/island UUID.
     */
    private void savePlayerData(@NonNull String uniqueID)
    {
        if (this.playerCacheData.containsKey(uniqueID))
        {
            // Clean History Data
            ChallengesPlayerData cachedData = this.playerCacheData.get(uniqueID);

            if (this.settings.getLifeSpan() > 0)
            {
                Calendar calendar = Calendar.getInstance();
                calendar.add(Calendar.DAY_OF_YEAR, -this.settings.getLifeSpan());
                long survivalTime = calendar.getTimeInMillis();

                Iterator<LogEntry> entryIterator = cachedData.getHistory().iterator();

                while (entryIterator.hasNext() && this.shouldBeRemoved(entryIterator.next(), survivalTime))
                {
                    entryIterator.remove();
                }
            }

            this.playersDatabase.saveObjectAsync(cachedData);
        }
    }


    // ---------------------------------------------------------------------
    // Section: Private methods that is used to process player/island data.
    // ---------------------------------------------------------------------


    /**
     * This method returns if given log entry stored time stamp is older then survivalTime.
     * @param entry Entry that must be checed.
     * @param survivalTime TimeStamp value.
     * @return true, if log entry is too old for database.
     */
    private boolean shouldBeRemoved(LogEntry entry, long survivalTime)
    {
        return entry.getTimestamp() < survivalTime;
    }



    /**
     * This method returns UUID that corresponds to player or player's island in given world.
     *
     * @param user of type User
     * @param world of type World
     * @return UUID
     */
    private String getDataUniqueID(User user, World world)
    {
        return this.getDataUniqueID(user.getUniqueId(), world);
    }


    /**
     * This method returns UUID that corresponds to player or player's island in given world.
     *
     * @param userID of type User
     * @param world of type World
     * @return UUID
     */
    private String getDataUniqueID(UUID userID, World world)
    {
        return this.getDataUniqueID(userID, world, false);
    }


    /**
     * This method returns UUID that corresponds to player or player's island in given world.
     * Team challenges (X2) force island-keyed storage so that one team effort produces one
     * shared completion / cooldown, regardless of the global {@code store-as-island-data} setting.
     *
     * @param userID of type UUID
     * @param world of type World
     * @param forceIslandData if true, always resolve to the island key when an island exists
     * @return UUID
     */
    private String getDataUniqueID(UUID userID, World world, boolean forceIslandData)
    {
        if (this.settings.isStoreAsIslandData() || forceIslandData)
        {
            Island island = this.addon.getIslands().getIsland(world, userID);

            if (island == null)
            {
                // If storage is in island mode and user does not have island, then it can happen.
                // This should never happen ...
                // For a forced (team) lookup fall back to the player key rather than a blank id.
                return forceIslandData ? userID.toString() : "";
            }
            else
            {
                // Unfortunately, island does not store UUID, just a string.
                return island.getUniqueId();
            }
        }
        else
        {
            return userID.toString();
        }
    }


    /**
     * Resolves the storage id for a specific challenge, forcing island-keyed storage when the
     * challenge is a team challenge (X2).
     *
     * @param userID player UUID
     * @param world world
     * @param challengeID challenge unique id (may be unknown)
     * @return storage id
     */
    private String getDataUniqueID(UUID userID, World world, String challengeID)
    {
        Challenge challenge = this.getChallenge(challengeID);
        return this.getDataUniqueID(userID, world, challenge != null && challenge.isTeamChallenge());
    }


    /**
     * Checks if a challengeID is complete or not
     *
     * @param storageDataID - PlayerData ID object who must be checked.
     * @param challengeID - Challenge uniqueID
     * @return - true if completed
     */
    private long getChallengeTimes(String storageDataID, String challengeID)
    {
        this.addPlayerData(storageDataID);
        return this.playerCacheData.get(storageDataID).getTimes(challengeID);
    }


    /**
     * Checks if a challenge with given ID is complete or not
     *
     * @param storageDataID - PlayerData ID object who must be checked.
     * @param challengeID - Challenge uniqueID
     * @return - true if completed
     */
    private boolean isChallengeComplete(String storageDataID, String challengeID)
    {
        this.addPlayerData(storageDataID);
        return this.playerCacheData.get(storageDataID).isChallengeDone(challengeID);
    }


    /**
     * Sets the challenge with given ID as complete and increments the number of times it has been
     * completed
     *
     * @param storageDataID - playerData ID
     * @param challengeID - challengeID
     */
    private void setChallengeComplete(@NonNull String storageDataID, @NonNull String challengeID)
    {
        this.setChallengeComplete(storageDataID, challengeID, 1);
    }


    /**
     * Sets the challenge with given ID as complete and increments the number of times it has been
     * completed
     *
     * @param storageDataID - playerData ID
     * @param challengeID - challengeID
     * @param count - how many times challenge is completed
     */
    private void setChallengeComplete(@NonNull String storageDataID, @NonNull String challengeID, int count)
    {
        this.addPlayerData(storageDataID);
        this.playerCacheData.get(storageDataID).addChallengeDone(challengeID, count);
        // Save
        this.savePlayerData(storageDataID);
    }


    /**
     * Reset the challenge with given ID to not done, and forget when it was last completed so that
     * the player does not have to wait for its timeout.
     *
     * @param storageDataID - playerData ID
     * @param challengeID - challenge ID
     */
    private void resetChallenge(@NonNull String storageDataID, @NonNull String challengeID)
    {
        this.addPlayerData(storageDataID);
        ChallengesPlayerData data = this.playerCacheData.get(storageDataID);
        data.getChallengeStatus().remove(challengeID);
        data.getChallengesTimestamp().remove(challengeID);
        // Save
        this.savePlayerData(storageDataID);
    }


    /**
     * Resets all the challenges for user in given GameMode.
     *
     * @param storageDataID - island owner's UUID
     * @param gameMode - GameMode name.
     */
    private void resetAllChallenges(@NonNull String storageDataID, @NonNull String gameMode)
    {
        this.addPlayerData(storageDataID);

        if (this.playerCacheData.containsKey(storageDataID))
        {
            // There may be a rare situation when player data cannot be loaded. Just avoid
            // error.
            this.playerCacheData.get(storageDataID).reset(gameMode);
        }
        else
        {
            // If object cannot be loaded remove it completely.
            this.playersDatabase.deleteID(storageDataID);
            this.addon.logError("Database object was not loaded. It is removed completely. Object Id: " + storageDataID);
        }

        // Save
        this.savePlayerData(storageDataID);
    }


    /**
     * Get the status on every level for required world and playerData
     *
     * @param user - player which level status must be acquired.
     * @param world - world which level status must be acquired.
     * @param gameMode - World Name where levels should be searched.
     * @return Level status - how many challenges still to do on which level
     */
    @NonNull
    private List<LevelStatus> getAllChallengeLevelStatus(User user, World world, String gameMode)
    {
        String storageDataID = this.getDataUniqueID(user, Util.getWorld(world));
        this.addPlayerData(storageDataID);
        ChallengesPlayerData playerData = this.playerCacheData.get(storageDataID);

        List<ChallengeLevel> challengeLevelList = this.getLevels(gameMode);

        List<LevelStatus> result = new ArrayList<>();

        // The first level is always unlocked and previous for it is null.
        ChallengeLevel previousLevel = null;
        int doneChallengeCount = 0;
        boolean previousUnlocked = true;

        // Get user's waiver add from permission
        // Get per-user waiver amount
        int waiverAdd = user
                .getPermissionValue(addon.getPlugin().getIWM().getPermissionPrefix(world) + "challenges.waiver-add", 0);
        if (waiverAdd < 0) {
            waiverAdd = 0;
        }

        // For each challenge level, check how many the storageDataID has done
        for (ChallengeLevel level : challengeLevelList)
        {
            // To find how many challenges user still must do in previous level, we must
            // know how many challenges there were and how many has been done. Then
            // remove waiver amount to get count of challenges that still necessary to do.

            List<Challenge> previousChallengeList = previousLevel == null ?
                Collections.emptyList() :
                this.getLevelChallenges(previousLevel);

            int challengesToDo = previousLevel == null ? 0 :
                    (previousChallengeList.size() - doneChallengeCount - (previousLevel.getWaiverAmount() + waiverAdd));

            List<Challenge> challengeList = this.getLevelChallenges(level);

            // As level already contains unique ids of challenges, just iterate through them.
            doneChallengeCount = (int) challengeList.stream().
                map(Challenge::getUniqueId).
                filter(playerData::isChallengeDone).
                count();

            // Mark if level is unlocked
            boolean unlocked = previousUnlocked && challengesToDo <= 0;

            result.add(new LevelStatus(
                    level,
                    previousLevel,
                    challengesToDo,
                challengeList.size() == doneChallengeCount,
                    unlocked));

            previousLevel = level;
            previousUnlocked = unlocked;
        }

        return result;
    }


    /**
     * This method returns LevelStatus object for given challenge level.
     * @param user User which level status must be acquired.
     * @param world World where level is living.
     * @param level Level which status must be calculated.
     * @return LevelStatus of given level.
     */
    @Nullable
    private LevelStatus getChallengeLevelStatus(User user, World world, @NonNull ChallengeLevel level)
    {
        String storageDataID = this.getDataUniqueID(user.getUniqueId(), Util.getWorld(world));
        this.addPlayerData(storageDataID);
        ChallengesPlayerData playerData = this.playerCacheData.get(storageDataID);

        List<ChallengeLevel> challengeLevelList = this.getLevels(world);

        int levelIndex = challengeLevelList.indexOf(level);

        if (levelIndex == -1)
        {
            return null;
        }
        else
        {
            ChallengeLevel previousLevel = levelIndex < 1 ? null : challengeLevelList.get(levelIndex - 1);

            List<Challenge> previousChallengeList = previousLevel == null ? Collections.emptyList() :
                this.getLevelChallenges(previousLevel);

            int challengesToDo = previousLevel == null ? 0 :
                (previousChallengeList.size() - previousLevel.getWaiverAmount()) -
                (int) previousChallengeList.stream().map(Challenge::getUniqueId).
                    filter(playerData::isChallengeDone).count();

            List<Challenge> challengeList = this.getLevelChallenges(level);

            // As level already contains unique ids of challenges, just iterate through them.
            int doneChallengeCount = (int) challengeList.stream().
                map(Challenge::getUniqueId).
                filter(playerData::isChallengeDone).
                count();

            return new LevelStatus(
                    level,
                    previousLevel,
                    challengesToDo,
                challengeList.size() == doneChallengeCount,
                    challengesToDo <= 0);
        }
    }

    /**
     * This method returns if given user has been already completed given level.
     * @param levelID Level that must be checked.
     * @param storageDataID User who need to be checked.
     * @return true, if level is already completed.
     */
    private boolean isLevelCompleted(@NonNull String storageDataID, @NonNull String levelID)
    {
        this.addPlayerData(storageDataID);
        return this.playerCacheData.get(storageDataID).isLevelDone(levelID);
    }


    /**
     * This method checks all level challenges and checks if all challenges are done.
     * @param level Level that must be checked.
     * @param storageDataID User who need to be checked.
     * @return true, if all challenges are done, otherwise false.
     */
    private boolean validateLevelCompletion(@NonNull String storageDataID, @NonNull ChallengeLevel level)
    {
        this.addPlayerData(storageDataID);
        ChallengesPlayerData playerData = this.playerCacheData.get(storageDataID);

        List<Challenge> challengeList = this.getLevelChallenges(level);

        long doneChallengeCount = challengeList.stream().
            map(Challenge::getUniqueId).
            filter(playerData::isChallengeDone).
            count();

        return challengeList.size() == doneChallengeCount;
    }


    /**
     * This method sets given level as completed.
     * @param levelID Level that must be completed.
     * @param storageDataID User who complete level.
     */
    private void setLevelComplete(@NonNull String storageDataID, @NonNull String levelID)
    {
        this.addPlayerData(storageDataID);
        this.playerCacheData.get(storageDataID).addCompletedLevel(levelID);
        // Save
        this.savePlayerData(storageDataID);
    }


    /**
     * This methods adds given log entry to database.
     *
     * @param storageDataID of type UUID
     * @param entry of type LogEntry
     */
    private void addLogEntry(@NonNull String storageDataID, @NonNull LogEntry entry)
    {
        // Store data only if it is enabled.

        if (this.settings.isStoreHistory())
        {
            this.addPlayerData(storageDataID);
            this.playerCacheData.get(storageDataID).addHistoryRecord(entry);
            // Save
            this.savePlayerData(storageDataID);
        }
    }


    // ---------------------------------------------------------------------
    // Section: Public methods for processing player/island data.
    // ---------------------------------------------------------------------


    /**
     * Gets statistic data.
     *
     * @param user the user
     * @param world the world
     * @param statistic the statistic
     * @return the statistic data
     */
    public int getStatisticData(User user, World world, Statistic statistic)
    {
        if (this.settings.isStoreAsIslandData())
        {
            Island island = this.addon.getIslands().getIsland(world, user);

            if (island == null)
            {
                return 0;
            }

            return island.getMemberSet().stream().map(Bukkit::getPlayer).
                filter(Objects::nonNull).
                mapToInt(player -> player.getStatistic(statistic)).
                sum();
        }
        else
        {
            return user.getPlayer().getStatistic(statistic);
        }
    }


    /**
     * Gets statistic data.
     *
     * @param user the user
     * @param world the world
     * @param statistic the statistic
     * @param material the material
     * @return the statistic data
     */
    public int getStatisticData(User user, World world, Statistic statistic, Material material)
    {
        if (this.settings.isStoreAsIslandData())
        {
            Island island = this.addon.getIslands().getIsland(world, user);

            if (island == null)
            {
                return 0;
            }

            return island.getMemberSet().stream().map(Bukkit::getPlayer).
                filter(Objects::nonNull).
                mapToInt(player -> player.getStatistic(statistic, material)).
                sum();
        }
        else
        {
            return user.getPlayer().getStatistic(statistic, material);
        }
    }


    /**
     * Gets statistic data.
     *
     * @param user the user
     * @param world the world
     * @param statistic the statistic
     * @param entity the entity
     * @return the statistic data
     */
    public int getStatisticData(User user, World world, Statistic statistic, EntityType entity)
    {
        if (this.settings.isStoreAsIslandData())
        {
            Island island = this.addon.getIslands().getIsland(world, user);

            if (island == null)
            {
                return 0;
            }

            return island.getMemberSet().stream().map(Bukkit::getPlayer).
                filter(Objects::nonNull).
                mapToInt(player -> player.getStatistic(statistic, entity)).
                sum();
        }
        else
        {
            return user.getPlayer().getStatistic(statistic, entity);
        }
    }


    /**
     * Returns the stored statistic baseline for a team statistic challenge (X3), or {@code -1} if
     * none has been recorded yet. Storage is island-keyed so the whole team shares the baseline.
     *
     * @param user any team member
     * @param world the world
     * @param key baseline key ({@code challengeId|statKey|memberUuid})
     * @return the baseline value, or -1 if absent
     */
    public int getStatisticBaseline(User user, World world, String key)
    {
        String storageID = this.getDataUniqueID(user.getUniqueId(), Util.getWorld(world), true);
        this.addPlayerData(storageID);
        return this.playerCacheData.get(storageID).getStatisticBaseline().getOrDefault(key, -1);
    }


    /**
     * Records the statistic baseline for a team statistic challenge (X3).
     *
     * @param user any team member
     * @param world the world
     * @param key baseline key ({@code challengeId|statKey|memberUuid})
     * @param value the value to store
     */
    public void setStatisticBaseline(User user, World world, String key, int value)
    {
        String storageID = this.getDataUniqueID(user.getUniqueId(), Util.getWorld(world), true);
        this.addPlayerData(storageID);
        this.playerCacheData.get(storageID).getStatisticBaseline().put(key, value);
        this.savePlayerData(storageID);
    }


    /**
     * This method returns if given user has completed given challenge in world.
     * @param user - User that must be checked.
     * @param world - World where challenge operates.
     * @param challenge - Challenge that must be checked.
     * @return True, if challenge is completed, otherwise - false.
     */
    public boolean isChallengeComplete(User user, World world, Challenge challenge)
    {
        return this.isChallengeComplete(user.getUniqueId(), world, challenge.getUniqueId());
    }


    /**
     * This method returns if given user has completed given challenge in world.
     * @param user - User that must be checked.
     * @param world - World where challenge operates.
     * @param challenge - Challenge that must be checked.
     * @return True, if challenge is completed, otherwise - false.
     */
    public boolean isChallengeComplete(UUID user, World world, Challenge challenge)
    {
        return this.isChallengeComplete(user, world, challenge.getUniqueId());
    }


    /**
     * This method returns if given user has completed given challenge in world.
     * @param user - User that must be checked.
     * @param world - World where challenge operates.
     * @param challengeID - Challenge that must be checked.
     * @return True, if challenge is completed, otherwise - false.
     */
    public boolean isChallengeComplete(UUID user, World world, String challengeID)
    {
        world = Util.getWorld(world);
        return this.isChallengeComplete(this.getDataUniqueID(user, world, challengeID), challengeID);
    }


    /**
     * This method returns if given user breached timeout for given challenge.
     * @param user - User that must be checked.
     * @param world - World where challenge operates.
     * @param challenge - Challenge that must be checked.
     * @return True, if challenge is breached timeout, otherwise - false.
     */
    public boolean isBreachingTimeOut(User user, World world, Challenge challenge)
    {
        if (challenge.getTimeout() <= 0)
        {
            // Challenge does not have a timeout.
            return false;
        }

        return System.currentTimeMillis() <
            this.getLastCompletionDate(user, world, challenge) + challenge.getTimeout();
    }


    /**
     * Gets last completion date for given challenge.
     *
     * @param user the user
     * @param world the world
     * @param challenge the challenge
     * @return the last completion date
     */
    public long getLastCompletionDate(User user, World world, Challenge challenge)
    {
        String userId = this.getDataUniqueID(user.getUniqueId(), Util.getWorld(world), challenge.isTeamChallenge());
        this.addPlayerData(userId);

        return this.playerCacheData.get(userId).getLastCompletionTime(challenge.getUniqueId());
    }


    /**
     * This method sets given challenge as completed.
     * @param user - Targeted user.
     * @param world - World where completion must be called.
     * @param challenge - That must be completed.
     */
    public void setChallengeComplete(User user, World world, Challenge challenge, int completionCount)
    {
        this.setChallengeComplete(user.getUniqueId(), world, challenge, completionCount);
    }


    /**
     * This method sets given challenge as completed.
     * @param userID - Targeted user.
     * @param world - World where completion must be called.
     * @param challenge - That must be completed.
     */
    public void setChallengeComplete(UUID userID, World world, Challenge challenge, int completionCount)
    {
        String storageID = this.getDataUniqueID(userID, Util.getWorld(world), challenge.isTeamChallenge());
        this.setChallengeComplete(storageID, challenge.getUniqueId(), completionCount);
        this.addLogEntry(storageID, new LogEntry.Builder("COMPLETE").
                data(USER_ID, userID.toString()).
                data(CHALLENGE_ID, challenge.getUniqueId()).
                data("completion-count", Integer.toString(completionCount)).
                build());

        // Fire event that user completes challenge
        Bukkit.getPluginManager().callEvent(
                new ChallengeCompletedEvent(challenge.getUniqueId(),
                        userID,
                        false,
                        completionCount));
    }


    /**
     * This method sets given challenge as completed.
     * @param userID - Targeted user.
     * @param world - World where completion must be called.
     * @param challenge - That must be completed.
     * @param adminID - admin who sets challenge as completed.
     */
    public void setChallengeComplete(UUID userID, World world, Challenge challenge, UUID adminID)
    {
        String storageID = this.getDataUniqueID(userID, Util.getWorld(world), challenge.isTeamChallenge());

        this.setChallengeComplete(storageID, challenge.getUniqueId());
        this.addLogEntry(storageID, new LogEntry.Builder("COMPLETE").
                data(USER_ID, userID.toString()).
                data(CHALLENGE_ID, challenge.getUniqueId()).
                data(ADMIN_ID, adminID == null ? "OP" : adminID.toString()).
                build());

        // Fire event that admin completes user challenge
        Bukkit.getPluginManager().callEvent(
                new ChallengeCompletedEvent(challenge.getUniqueId(),
                        userID,
                        true,
                        1));
    }


    /**
     * This method resets given challenge.
     * @param userID - Targeted user.
     * @param world - World where reset must be called.
     * @param challenge - That must be reset.
     */
    public void resetChallenge(UUID userID, World world, Challenge challenge, UUID adminID)
    {
        String storageID = this.getDataUniqueID(userID, Util.getWorld(world), challenge.isTeamChallenge());

        this.resetChallenge(storageID, challenge.getUniqueId());
        this.addLogEntry(storageID, new LogEntry.Builder(RESET).
                data(USER_ID, userID.toString()).
                data(CHALLENGE_ID, challenge.getUniqueId()).
                data(ADMIN_ID, adminID == null ? RESET : adminID.toString()).
                build());

        // Fire event that admin resets user challenge
        Bukkit.getPluginManager().callEvent(
                new ChallengeResetEvent(challenge.getUniqueId(),
                        userID,
                        true,
                        RESET));
    }


    /**
     * Resets the given challenge for everyone who has completed it, including players who are offline. The
     * stored data is read off the main thread; the reset itself and the returned future complete on the main
     * thread. Like a single reset this also forgets the last completion time, so nobody is left waiting for
     * the challenge's timeout.
     *
     * @param challenge - Challenge that must be reset.
     * @param adminID - admin ID, or null if there is none.
     * @return future with the number of player (or island) records that were reset. It completes exceptionally
     * if the stored data could not be read, in which case nothing was reset.
     */
    public CompletableFuture<Integer> resetChallengeForEveryone(@NonNull Challenge challenge, @Nullable UUID adminID)
    {
        CompletableFuture<Integer> result = new CompletableFuture<>();

        Bukkit.getScheduler().runTaskAsynchronously(this.addon.getPlugin(), () -> {
            try
            {
                List<ChallengesPlayerData> stored = this.loadAllPlayerData();
                Bukkit.getScheduler().runTask(this.addon.getPlugin(),
                    () -> result.complete(this.resetChallengeInRecords(stored, challenge, adminID)));
            }
            catch (RuntimeException e)
            {
                Bukkit.getScheduler().runTask(this.addon.getPlugin(), () -> result.completeExceptionally(e));
            }
        });

        return result;
    }


    /**
     * Resets the challenge in every record where it is completed.
     *
     * @param stored - records read from the database.
     * @param challenge - Challenge that must be reset.
     * @param adminID - admin ID, or null if there is none.
     * @return number of records that were reset.
     */
    private int resetChallengeInRecords(List<ChallengesPlayerData> stored, Challenge challenge, @Nullable UUID adminID)
    {
        String challengeID = challenge.getUniqueId();
        Map<String, ChallengesPlayerData> records = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        stored.forEach(data -> records.put(data.getUniqueId(), data));
        // What is in memory may be newer than what has been saved
        records.putAll(this.playerCacheData);

        int count = 0;

        for (ChallengesPlayerData data : records.values())
        {
            if (!data.isChallengeDone(challengeID))
            {
                continue;
            }

            count++;
            data.getChallengeStatus().remove(challengeID);
            data.getChallengesTimestamp().remove(challengeID);

            UUID userID = this.getRecordOwner(data.getUniqueId());

            if (this.settings.isStoreHistory())
            {
                data.addHistoryRecord(new LogEntry.Builder(RESET).
                    data(USER_ID, userID == null ? data.getUniqueId() : userID.toString()).
                    data(CHALLENGE_ID, challengeID).
                    data(ADMIN_ID, adminID == null ? RESET : adminID.toString()).
                    build());
            }

            this.playersDatabase.saveObjectAsync(data);

            if (userID != null)
            {
                Bukkit.getPluginManager().callEvent(new ChallengeResetEvent(challengeID, userID, true, RESET));
            }
        }

        return count;
    }


    /**
     * Records belong to an island when data is stored per island or the challenge is a team one, and to a
     * player otherwise.
     *
     * @param storageDataID - ID of the record.
     * @return the island owner or the player, or null if the island is gone or has no owner.
     */
    @Nullable
    private UUID getRecordOwner(String storageDataID)
    {
        if (this.addon.getIslands().isIslandId(storageDataID))
        {
            return this.addon.getIslands().getIslandById(storageDataID, false).map(Island::getOwner).orElse(null);
        }

        try
        {
            return UUID.fromString(storageDataID);
        }
        catch (IllegalArgumentException _)
        {
            // An island that no longer exists
            return null;
        }
    }


    /**
     * This method resets all challenges in given world.
     * @param user - Targeted user.
     * @param world - World where challenges must be reset.
     */
    public void resetAllChallenges(User user, World world)
    {
        this.resetAllChallenges(user.getUniqueId(), world, null);
    }


    /**
     * This method resets all challenges in given world.
     * @param userID - Targeted user.
     * @param world - World where challenges must be reset.
     * @param adminID - admin iD
     */
    public void resetAllChallenges(@NonNull UUID userID, World world, @Nullable UUID adminID)
    {
        String storageID = this.getDataUniqueID(userID, Util.getWorld(world));

        this.islandWorldManager.getAddon(world).ifPresent(gameMode -> {
            this.resetAllChallenges(storageID, gameMode.getDescription().getName());
            this.addLogEntry(storageID, new LogEntry.Builder("RESET_ALL")
                    .
                    data(USER_ID, userID.toString()).
                    data(ADMIN_ID, adminID == null ? "ISLAND_RESET" : adminID.toString()).
                    build());

            // Fire event that admin resets user challenge
            Bukkit.getPluginManager().callEvent(
                    new ChallengeResetAllEvent(gameMode.getDescription().getName(),
                            userID,
                            adminID != null,
                            adminID == null ? "ISLAND_RESET" : "RESET_ALL"));
        });
    }


    /**
     * Checks if a challenge is complete or not
     *
     * @param user - User that must be checked.
     * @param world - World where challenge operates.
     * @param challenge - Challenge that must be checked.
     * @return - true if completed
     */
    public long getChallengeTimes(User user, World world, Challenge challenge)
    {
        return this.getChallengeTimes(user, world, challenge.getUniqueId());
    }


    /**
     * Checks if a challenge is complete or not
     *
     * @param user - User that must be checked.
     * @param world - World where challenge operates.
     * @param challenge - Challenge that must be checked.
     * @return - true if completed
     */
    public long getChallengeTimes(User user, World world, String challenge)
    {
        world = Util.getWorld(world);
        return this.getChallengeTimes(this.getDataUniqueID(user.getUniqueId(), world, challenge), challenge);
    }


    /**
     * This method returns if given user has been already completed given level.
     * @param world World where level must be checked.
     * @param level Level that must be checked.
     * @param user User who need to be checked.
     * @return true, if level is already completed.
     */
    public boolean isLevelCompleted(User user, World world, ChallengeLevel level)
    {
        return this.isLevelCompleted(this.getDataUniqueID(user, Util.getWorld(world)), level.getUniqueId());
    }


    /**
     * This method returns if given user has unlocked given level.
     * @param world World where level must be checked.
     * @param level Level that must be checked.
     * @param user User who need to be checked.
     * @return true, if level is unlocked.
     */
    public boolean isLevelUnlocked(User user, World world, ChallengeLevel level)
    {
        return this.islandWorldManager.getAddon(world).filter(gameMode -> this
                .getAllChallengeLevelStatus(user, world, gameMode.getDescription().getName())
                .stream().
                filter(LevelStatus::isUnlocked).
                anyMatch(lv -> lv.getLevel().equals(level))).
                isPresent();

    }


    /**
     * This method sets given level as completed.
     * @param world World where level must be completed.
     * @param level Level that must be completed.
     * @param user User who need to be updated.
     */
    public void setLevelComplete(User user, World world, ChallengeLevel level)
    {
        String storageID = this.getDataUniqueID(user, Util.getWorld(world));

        this.setLevelComplete(storageID, level.getUniqueId());
        this.addLogEntry(storageID, new LogEntry.Builder("COMPLETE_LEVEL").
                data(USER_ID, user.getUniqueId().toString()).
                data("level", level.getUniqueId()).build());

        // Fire event that user completes level
        Bukkit.getPluginManager().callEvent(
                new LevelCompletedEvent(level.getUniqueId(),
                        user.getUniqueId(),
                        false));
    }


    /**
     * This method checks all level challenges and checks if all challenges are done.
     * @param world World where level must be validated.
     * @param level Level that must be validated.
     * @param user User who need to be validated.
     * @return true, if all challenges are done, otherwise false.
     */
    public boolean validateLevelCompletion(User user, World world, ChallengeLevel level)
    {
        return this.validateLevelCompletion(this.getDataUniqueID(user, Util.getWorld(world)), level);
    }


    /**
     * This method attempts to complete a level for a user by validating all challenges
     * in the level are complete. If the level is completable, it marks the level as complete
     * and fires a LevelCompletedEvent.
     *
     * @param user User who completed the level.
     * @param world World where level must be completed.
     * @param challenge Challenge whose level should be checked.
     * @return The completed ChallengeLevel if level was completed, null otherwise.
     */
    @Nullable
    public ChallengeLevel tryCompleteLevel(User user, World world, Challenge challenge)
    {
        ChallengeLevel level = this.getCompletableLevel(user, world, challenge);
        if (level != null)
        {
            this.setLevelComplete(user, world, level);
        }
        return level;
    }


    /**
     * This method attempts to complete a level for a user via admin action.
     * Similar to tryCompleteLevel but fires an admin LevelCompletedEvent.
     *
     * @param user User who had the level completed by admin.
     * @param world World where level must be completed.
     * @param challenge Challenge whose level should be checked.
     * @return The completed ChallengeLevel if level was completed, null otherwise.
     */
    @Nullable
    public ChallengeLevel tryCompleteLevelAdmin(User user, World world, Challenge challenge)
    {
        ChallengeLevel level = this.getCompletableLevel(user, world, challenge);
        if (level != null)
        {
            this.setLevelCompleteAdmin(user, world, level);
        }
        return level;
    }


    /**
     * Helper method that checks if a level is completable (all challenges done, not already
     * completed, and not a free level).
     *
     * @param user User to check for.
     * @param world World to check in.
     * @param challenge Challenge whose level to check.
     * @return The ChallengeLevel if completable, null otherwise.
     */
    @Nullable
    private ChallengeLevel getCompletableLevel(User user, World world, Challenge challenge)
    {
        String levelID = challenge.getLevel();
        if (levelID.equals(ChallengesManager.FREE))
        {
            return null;
        }

        ChallengeLevel level = this.getLevel(challenge);
        if (level == null)
        {
            return null;
        }

        if (this.isLevelCompleted(user, world, level))
        {
            return null;
        }

        if (!this.validateLevelCompletion(user, world, level))
        {
            return null;
        }

        return level;
    }


    /**
     * Helper method to set a level as complete by admin and fire an admin event.
     *
     * @param user User who had the level completed.
     * @param world World where level was completed.
     * @param level Level to mark as complete.
     */
    private void setLevelCompleteAdmin(User user, World world, ChallengeLevel level)
    {
        String storageID = this.getDataUniqueID(user, Util.getWorld(world));

        this.setLevelComplete(storageID, level.getUniqueId());
        this.addLogEntry(storageID, new LogEntry.Builder("COMPLETE_LEVEL").
                data(USER_ID, user.getUniqueId().toString()).
                data("level", level.getUniqueId()).build());

        // Fire admin event that admin completes level
        Bukkit.getPluginManager().callEvent(
                new LevelCompletedEvent(level.getUniqueId(),
                        user.getUniqueId(),
                        true));
    }


    /**
     * This method returns LevelStatus object for given challenge level.
     * @param uniqueId UUID of user who need to be validated.
     * @param world World where level must be validated.
     * @param level Level that must be validated.
     * @return LevelStatus of given level.
     */
    @Nullable
    public LevelStatus getChallengeLevelStatus(UUID uniqueId, World world, ChallengeLevel level)
    {
        User user = User.getInstance(uniqueId);
        return this.getChallengeLevelStatus(user, world, level);
    }


    /**
     * Get the status on every level for required world and user
     *
     * @param user - user which levels should be checked
     * @param world - World where levels should be searched.
     * @return Level status - how many challenges still to do on which level
     */
    @NonNull
    public List<LevelStatus> getAllChallengeLevelStatus(User user, World world)
    {
        return this.islandWorldManager.getAddon(world).map(gameMode ->
            this.getAllChallengeLevelStatus(
                    user, world, gameMode.getDescription().getName()))
                .orElse(Collections.emptyList());
    }


    /**
     * This method returns latest ChallengeLevel object that is unlocked.
     * @param user user who latest unlocked level must be returned.
     * @param world World where level operates.
     * @return ChallengeLevel for latest unlocked level.
     */
    @Nullable
    public ChallengeLevel getLatestUnlockedLevel(User user, World world)
    {
        LevelStatus lastStatus = null;

        for (Iterator<LevelStatus> statusIterator = this.getAllChallengeLevelStatus(user, world).iterator();
            statusIterator.hasNext() && (lastStatus == null || lastStatus.isUnlocked());)
        {
            lastStatus = statusIterator.next();
        }

        return lastStatus != null ? lastStatus.getPreviousLevel() : null;
    }


    /**
     * Returns if the given level is last leve in given world.
     *
     * @param level the level
     * @param world the world
     * @return the boolean
     */
    public boolean isLastLevel(ChallengeLevel level, World world)
    {
        List<ChallengeLevel> levels = this.getLevels(world);

        return levels.getLast() == level;
    }


    // ---------------------------------------------------------------------
    // Section: Challenges related methods
    // ---------------------------------------------------------------------


    /**
     * Get the list of all challenge unique names for world.
     *
     * @param world - the world to check
     * @return List of challenge names
     */
    public List<String> getAllChallengesNames(@NonNull World world)
    {
        return this.islandWorldManager.getAddon(world).map(gameMode ->
            this.challengeCacheData.values().stream().
                filter(challenge -> challenge.matchGameMode(gameMode.getDescription().getName())).
                sorted(this.challengeComparator).
                map(Challenge::getUniqueId).
                collect(Collectors.toList())).
            orElse(Collections.emptyList());
    }


    /**
     * Get the list of all challenge for world.
     *
     * @param world - the world to check
     * @return List of challenges
     */
    public List<Challenge> getAllChallenges(@NonNull World world)
    {
        return this.islandWorldManager.getAddon(world).map(gameMode ->
            this.challengeCacheData.values().stream().
                filter(challenge -> challenge.matchGameMode(gameMode.getDescription().getName())).
                sorted(this.challengeComparator).
                collect(Collectors.toList())).
            orElse(Collections.emptyList());
    }


    /**
     * Free challenges... Challenges without a level.
     * @param world World in which challenges must be searched.
     * @return List with free challenges in given world.
     */
    public List<Challenge> getFreeChallenges(@NonNull World world)
    {
        // Free Challenges hides under FREE level.
        return this.islandWorldManager.getAddon(world).map(gameMode ->
            this.challengeCacheData.values().stream().
                filter(challenge -> challenge.getLevel().equals(FREE) &&
                    challenge.matchGameMode(gameMode.getDescription().getName())).
                sorted(Comparator.comparing(Challenge::getOrder)).
                collect(Collectors.toList())).
                orElse(Collections.emptyList());
    }


    /**
     * Level which challenges must be received
     * @param level Challenge level.
     * @return List with challenges in given level.
     */
    public List<Challenge> getLevelChallenges(ChallengeLevel level)
    {
        return this.getLevelChallenges(level,
            this.addon.getChallengesSettings().isIncludeUndeployed());
    }


    /**
     * Level which challenges must be received
     * @param level Challenge level.
     * @param includeUndeployed if true, then include challenges that are not deployed.
     * @return List with challenges in given level.
     */
    public List<Challenge> getLevelChallenges(ChallengeLevel level, boolean includeUndeployed)
    {
        return level.getChallenges().stream().
                map(this::getChallenge).
                filter(Objects::nonNull).
                filter(challenge -> includeUndeployed || challenge.isDeployed()).
                sorted(Comparator.comparing(Challenge::getOrder)).
                collect(Collectors.toList());
    }


    /**
     * Get challenge by name. Case sensitive
     *
     * @param name - unique name of challenge
     * @return - challenge or null if it does not exist
     */
    @Nullable
    public Challenge getChallenge(String name)
    {
        if (this.challengeCacheData.containsKey(name))
        {
            return this.challengeCacheData.get(name);
        }
        else
        {
            // check database.
            if (this.challengeDatabase.objectExists(name))
            {
                Challenge challenge = this.challengeDatabase.loadObject(name);

                if (challenge != null)
                {
                    this.challengeCacheData.put(name, challenge);
                    return challenge;
                }
                else
                {
                    this.addon.logError("Tried to load NULL challenge object!");
                }
            }
        }

        return null;
    }


    /**
     * Check if a challenge exists - case insensitive
     *
     * @param name - name of challenge
     * @return true if it exists, otherwise false
     */
    public boolean containsChallenge(String name)
    {
        return getChallenge(name) != null;
    }


    /**
     * This method creates and returns new challenge with given uniqueID.
     * @param uniqueID - new ID for challenge.
     * @param requirements - requirements object, as it is not changeable anymore.
     * @return Challenge that is currently created.
     */
    @Nullable
    public Challenge createChallenge(String uniqueID, String name, Challenge.ChallengeType type, Requirements requirements)
    {
        if (!this.containsChallenge(uniqueID))
        {
            Challenge challenge = new Challenge();
            challenge.setUniqueId(uniqueID);
            challenge.setFriendlyName(name);
            challenge.setRequirements(requirements);
            challenge.setChallengeType(type);

            this.saveChallenge(challenge);
            this.loadChallenge(challenge);

            return challenge;
        }
        else
        {
            return null;
        }
    }


    /**
     * This method removes challenge from cache and memory.
     * TODO: This will not remove challenge from user data. Probably should do it.
     * @param challenge that must be removed.
     */
    public void deleteChallenge(Challenge challenge)
    {
        if (this.challengeCacheData.containsKey(challenge.getUniqueId()))
        {
            // First remove challenge from its owner level.

            if (!challenge.getLevel().equals(FREE))
            {
                ChallengeLevel level = this.getLevel(challenge.getLevel());

                if (level != null)
                {
                    this.removeChallengeFromLevel(challenge, level);
                }
            }

            // Afterwards remove challenge from the database.

            this.challengeCacheData.remove(challenge.getUniqueId());
            this.challengeDatabase.deleteObject(challenge);
        }
    }


    /**
     * This method returns number of challenges in given world.
     * @param world World where challenge count must be returned.
     * @return Number of challenges in given world.
     */
    public int getChallengeCount(World world)
    {
        return (int) this.getAllChallenges(world).stream().
            filter(challenge -> this.settings.isIncludeUndeployed() || challenge.isDeployed()).
            count();
    }


    /**
     * This method returns number of completed challenges in given world.
     * @param user User which completed challenge count must be returned.
     * @param world World where challenge count must be returned.
     * @return Number of completed challenges by given user in given world.
     */
    public long getCompletedChallengeCount(User user, World world)
    {
        return this.getAllChallenges(world).stream().
            filter(challenge -> this.getChallengeTimes(user, world, challenge) > 0).
            count();
    }


    /**
     * This method returns total number of all completion times for all challenges in given world.
     * @param user User which total completion count must be returned.
     * @param world World where challenge count must be returned.
     * @return Sum of completion count for all challenges by given user in given world.
     */
    public long getTotalChallengeCompletionCount(User user, World world)
    {
        return this.getAllChallenges(world).stream().
            mapToLong(challenge -> this.getChallengeTimes(user, world, challenge)).
            sum();
    }


    /**
     * This method returns completed challenge count in given level.
     * @param user User which should be checked
     * @param world World where challenges are operating
     * @param level Level which challenges must be checked.
     * @return Number of completed challenges in given level.
     */
    public long getLevelCompletedChallengeCount(User user, World world, ChallengeLevel level)
    {
        return this.getLevelChallenges(level).stream().
            filter(challenge -> this.getChallengeTimes(user, world, challenge) > 0).
            count();
    }


    // ---------------------------------------------------------------------
    // Section: Level related methods
    // ---------------------------------------------------------------------


    /**
     * This method returns list of challenge levels in given world.
     * @param world for which levels must be searched.
     * @return List with challenges in given world.
     */
    public List<ChallengeLevel> getLevels(@NonNull World world)
    {
        return this.islandWorldManager.getAddon(world).map(gameMode ->
            this.getLevels(gameMode.getDescription().getName())).
            orElse(Collections.emptyList());
    }


    /**
     * This method returns list of challenge levels in given gameMode.
     * @param gameMode for which levels must be searched.
     * @return List with challengeLevel in given gameMode.
     */
    private List<ChallengeLevel> getLevels(String gameMode)
    {
        // TODO: Probably need to check also database.
        return this.levelCacheData.values().stream().
            sorted(ChallengeLevel::compareTo).
            filter(level -> level.matchGameMode(gameMode)).
            collect(Collectors.toList());
    }


    /**
     * This method returns list of challenge levels in given gameMode.
     * @param world for which levels must be searched.
     * @return List with challengeLevel uniqueIds in given world.
     */
    public List<String> getLevelNames(@NonNull World world)
    {
        return this.islandWorldManager.getAddon(world).map(gameMode ->
            this.levelCacheData.values().stream().
                sorted(ChallengeLevel::compareTo).
                filter(level -> level.matchGameMode(gameMode.getDescription().getName())).
                map(ChallengeLevel::getUniqueId).
                collect(Collectors.toList())).
            orElse(Collections.emptyList());
    }


    /**
     * Get challenge level by its challenge.
     *
     * @param challenge - challenge which level must be returned.
     * @return - challenge level or null if it does not exist
     */
    @Nullable
    public ChallengeLevel getLevel(Challenge challenge)
    {
        if (!challenge.getLevel().equals(FREE))
        {
            return this.getLevel(challenge.getLevel());
        }

        return new ChallengeLevel();
    }


    /**
     * Get challenge level by name. Case sensitive
     *
     * @param name - unique name of challenge level
     * @return - challenge level or null if it does not exist
     */
    @Nullable
    public ChallengeLevel getLevel(String name)
    {
        if (this.levelCacheData.containsKey(name))
        {
            return this.levelCacheData.get(name);
        }
        else
        {
            // check database.
            if (this.levelDatabase.objectExists(name))
            {
                ChallengeLevel level = this.levelDatabase.loadObject(name);

                if (level != null)
                {
                    this.levelCacheData.put(name, level);
                    return level;
                }
                else
                {
                    this.addon.logError("Tried to load NULL level.");
                }
            }
        }

        return null;
    }


    /**
     * Check if a challenge level exists - case insensitive
     *
     * @param name - name of challenge level
     * @return true if it exists, otherwise false
     */
    public boolean containsLevel(String name)
    {
        if (this.levelCacheData.containsKey(name))
        {
            return true;
        }
        else
        {
            // check database.
            if (this.levelDatabase.objectExists(name))
            {
                ChallengeLevel level = this.levelDatabase.loadObject(name);

                if (level != null)
                {
                    this.levelCacheData.put(name, level);
                    return true;
                }
                else
                {
                    this.addon.logError("Tried to load NULL level.");
                }
            }
        }

        return false;
    }


    /**
     * This method adds given challenge to given challenge level.
     * @param newChallenge Challenge who must change owner.
     * @param newLevel Level to add to - must exist already
     */
    public void addChallengeToLevel(Challenge newChallenge, ChallengeLevel newLevel)
    {
        if (newChallenge.getLevel().equals(FREE))
        {
            newLevel.getChallenges().add(newChallenge.getUniqueId());
            newChallenge.setLevel(newLevel.getUniqueId());

            this.saveLevel(newLevel);
            this.saveChallenge(newChallenge);
        }
        else
        {
            ChallengeLevel oldLevel = this.getLevel(newChallenge.getLevel());

            if (oldLevel == null || !oldLevel.equals(newLevel))
            {
                this.removeChallengeFromLevel(newChallenge, newLevel);
                newLevel.getChallenges().add(newChallenge.getUniqueId());
                newChallenge.setLevel(newLevel.getUniqueId());

                this.saveLevel(newLevel);
                this.saveChallenge(newChallenge);
            }
        }
    }


    /**
     * This method removes given challenge from given challenge level.
     * @param challenge Challenge which must leave level.
     * @param level level which lost challenge
     */
    public void removeChallengeFromLevel(Challenge challenge, ChallengeLevel level)
    {
        if (level.getChallenges().contains(challenge.getUniqueId()))
        {
            level.getChallenges().remove(challenge.getUniqueId());
            challenge.setLevel(FREE);
            this.saveLevel(level);
            this.saveChallenge(challenge);
        }
    }


    /**
     * This method creates and returns new challenges level with given uniqueID.
     * @param uniqueID - new ID for challenge level.
     * @param name Name - name of the level.
     * @param world World where level is created.
     * @return ChallengeLevel that is currently created.
     */
    @Nullable
    public ChallengeLevel createLevel(String uniqueID, String name, World world)
    {
        if (!this.containsLevel(uniqueID))
        {
            ChallengeLevel level = new ChallengeLevel();
            level.setUniqueId(uniqueID);
            level.setFriendlyName(name);
            level.setWorld(world.getName());

            this.saveLevel(level);
            this.loadLevel(level);

            return level;
        }
        else
        {
            return null;
        }
    }


    /**
     * This method removes challenge level from cache and memory.
     * TODO: This will not remove level from user data. Probably should do it.
     * @param challengeLevel Level that must be removed.
     */
    public void deleteChallengeLevel(ChallengeLevel challengeLevel)
    {
        if (this.levelCacheData.containsKey(challengeLevel.getUniqueId()))
        {
            this.levelCacheData.remove(challengeLevel.getUniqueId());

            // Remove challenge level from challenges object.
            if (!challengeLevel.getChallenges().isEmpty())
            {
                challengeLevel.getChallenges().forEach(challengeID -> {
                    Challenge challenge = this.getChallenge(challengeID);

                    if (challenge != null)
                    {
                        challenge.setLevel(ChallengesManager.FREE);
                    }
                });
            }

            this.levelDatabase.deleteObject(challengeLevel);

            this.addon.getPlugin().getPlaceholdersManager().
            unregisterPlaceholder("challenges_completed_challenge_count_per_level_" + challengeLevel.getUniqueId());
        }
    }


    /**
     * This method returns if in given world has any stored challenge or level.
     * @param world World that needs to be checked
     * @return {@code true} if world has any challenge or level, otherwise {@code false}
     */
    public boolean hasAnyChallengeData(@NonNull World world)
    {
        return this.islandWorldManager.getAddon(world).filter(gameMode ->
            this.hasAnyChallengeData(gameMode.getDescription().getName())).isPresent();
    }


    /**
     * This method returns if in given gameMode has any stored challenge or level.
     * @param gameMode GameMode addon name that needs to be checked
     * @return {@code true} if gameMode has any challenge or level, otherwise {@code false}
     */
    public boolean hasAnyChallengeData(@NonNull String gameMode)
    {
        return this.challengeCacheData.values().stream().anyMatch(challenge -> challenge.matchGameMode(gameMode)) ||
            this.levelCacheData.values().stream().anyMatch(level -> level.matchGameMode(gameMode)) ||
            this.challengeDatabase.loadObjects().stream().anyMatch(challenge -> challenge.matchGameMode(gameMode)) ||
            this.levelDatabase.loadObjects().stream().anyMatch(level -> level.matchGameMode(gameMode));
    }


    /**
     * This method returns number of levels in given world.
     * @param world World where level count must be returned.
     * @return Number of levels in given world.
     */
    public int getLevelCount(World world)
    {
        return this.getLevels(world).size();
    }


    /**
     * This method returns number of completed levels in given world.
     * @param user User which completed level count must be returned.
     * @param world World where level count must be returned.
     * @return Number of completed levels by given user in given world.
     */
    public long getCompletedLevelCount(User user, World world)
    {
        return this.getAllChallengeLevelStatus(user, world).stream().
            filter(LevelStatus::isComplete).
            count();
    }


    /**
     * This method returns number of unlocked levels in given world.
     * @param user User which unlocked level count must be returned.
     * @param world World where level count must be returned.
     * @return Number of unlocked levels by given user in given world.
     */
    public long getUnlockedLevelCount(User user, World world)
    {
        return this.getAllChallengeLevelStatus(user, world).stream().
            filter(LevelStatus::isUnlocked).
            count();
    }
}