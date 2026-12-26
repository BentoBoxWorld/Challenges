package world.bentobox.challenges.tasks;



import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.PriorityQueue;
import java.util.Queue;
import java.util.Random;
import java.util.UUID;
import java.util.function.Function;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Keyed;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.advancement.AdvancementProgress;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.BoundingBox;
import org.eclipse.jdt.annotation.Nullable;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import world.bentobox.bentobox.api.localization.TextVariables;
import world.bentobox.bentobox.api.user.User;
import world.bentobox.bentobox.database.objects.Island;
import world.bentobox.bentobox.util.Util;
import world.bentobox.challenges.ChallengesAddon;
import world.bentobox.challenges.database.object.Challenge;
import world.bentobox.challenges.database.object.ChallengeLevel;
import world.bentobox.challenges.database.object.requirements.CheckPapi;
import world.bentobox.challenges.database.object.requirements.InventoryRequirements;
import world.bentobox.challenges.database.object.requirements.IslandRequirements;
import world.bentobox.challenges.database.object.requirements.OtherRequirements;
import world.bentobox.challenges.database.object.requirements.StatisticRequirements;
import world.bentobox.challenges.database.object.requirements.StatisticRequirements.StatisticRec;
import world.bentobox.challenges.managers.ChallengesManager;
import world.bentobox.challenges.utils.Constants;
import world.bentobox.challenges.utils.TeamChallengeUtils;
import world.bentobox.challenges.utils.Utils;


/**
 * Run when a user tries to complete a challenge
 * @author tastybento
 *
 */
public class TryToComplete
{
    // ---------------------------------------------------------------------
    // Section: Variables
    // ---------------------------------------------------------------------

    /**
     * Challenges addon variable.
     */
    private final ChallengesAddon addon;

    /**
     * Challenges manager for addon.
     */
    private ChallengesManager manager;

    /**
     * World where all checks are necessary.
     */
    private World world;

    /**
     * User who is completing challenge.
     */
    private User user;

    /**
     * Permission prefix string.
     */
    private String permissionPrefix;

    /**
     * Challenge that should be completed.
     */
    private Challenge challenge;

    /**
     * Variable that will be used to avoid multiple empty object generation.
     */
    private final ChallengeResult emptyResult = new ChallengeResult();

    /**
     * Random number generator for reward chance rolls.
     */
    private final Random random = new Random();

    // ---------------------------------------------------------------------
    // Section: Builder
    // ---------------------------------------------------------------------


    /**
     * @param user User who completes the challenge.
     * @return this object.
     * @deprecated Use {@link #complete} or the full constructor.
     */
    @Deprecated(since = "0.5.0")
    public TryToComplete user(User user)
    {
        this.user = user;
        return this;
    }


    /**
     * @param addon Challenges addon.
     * @deprecated Use {@link #complete} or the full constructor.
     */
    @Deprecated(since = "0.5.0")
    public TryToComplete(ChallengesAddon addon)
    {
        this.addon = addon;
    }


    // ---------------------------------------------------------------------
    // Section: Constructor
    // ---------------------------------------------------------------------


    /**
     * @param addon - Challenges Addon.
     * @param user - User who performs challenge.
     * @param challenge - Challenge that should be completed.
     * @param world - World where completion may occur.
     * @param topLabel - Label of the top command.
     * @param permissionPrefix - Permission prefix for GameMode addon.
     */
    public TryToComplete(ChallengesAddon addon,
            User user,
            Challenge challenge,
            World world,
            String topLabel,
            String permissionPrefix)
    {
        this.addon = addon;
        this.world = world;
        this.permissionPrefix = permissionPrefix;
        this.user = user;
        this.manager = addon.getChallengesManager();
        // To avoid any modifications that may occur to challenges in current completion
        // just clone it.
        this.challenge = challenge.copy();
    }


    /**
     * This static method allows complete challenge and get result about completion.
     * @param addon - Challenges Addon.
     * @param user - User who performs challenge.
     * @param challenge - Challenge that should be completed.
     * @param world - World where completion may occur.
     * @param topLabel - Label of the top command.
     * @param permissionPrefix - Permission prefix for GameMode addon.
     * @return true, if challenge is completed, otherwise false.
     */
    public static boolean complete(ChallengesAddon addon,
            User user,
            Challenge challenge,
            World world,
            String topLabel,
            String permissionPrefix)
    {
        return TryToComplete.complete(addon, user, challenge, world, topLabel, permissionPrefix, 1);
    }


    /**
     * This static method allows complete challenge and get result about completion.
     * @param addon - Challenges Addon.
     * @param user - User who performs challenge.
     * @param challenge - Challenge that should be completed.
     * @param world - World where completion may occur.
     * @param topLabel - Label of the top command.
     * @param permissionPrefix - Permission prefix for GameMode addon.
     * @param maxTimes - Integer that represents how many times user wants to complete challenges.
     * @return true, if challenge is completed, otherwise false.
     */
    public static boolean complete(ChallengesAddon addon,
            User user,
            Challenge challenge,
            World world,
            String topLabel,
            String permissionPrefix,
            int maxTimes)
    {
        return new TryToComplete(addon, user, challenge, world, topLabel, permissionPrefix).
                build(maxTimes).meetsRequirements;
    }


    // ---------------------------------------------------------------------
    // Section: Methods
    // ---------------------------------------------------------------------


    /**
     * This method checks if challenge can be done, and complete it, if it is possible.
     * @return ChallengeResult object, that contains completion status.
     */
    ChallengeResult build(int maxTimes)
    {
        // Check if can complete challenge
        ChallengeResult result = this.checkIfCanCompleteChallenge(maxTimes);

        if (!result.isMeetsRequirements())
        {
            return result;
        }

        this.fullFillRequirements(result);

        // Validation to avoid rewarding if something goes wrong in removing requirements.

        if (!result.isMeetsRequirements())
        {
            // Entities and blocks will not be restored.
            this.returnRemovedItems(result);
            return result;
        }

        // If challenge was not completed then reward items for completing it first time.
        if (!result.wasCompleted())
        {
            this.giveFirstTimeRewards(result);
        }

        if (result.wasCompleted() || result.getFactor() > 1)
        {
            this.giveRepeatRewards(result);
        }

        // Mark as complete
        this.manager.setChallengeComplete(this.user, this.world, this.challenge, result.getFactor());

        // Check level completion for non-free challenges
        if (!result.wasCompleted())
        {
            ChallengeLevel level = this.manager.tryCompleteLevel(this.user, this.world, this.challenge);

            if (level != null)
            {
                this.giveLevelRewards(level);
            }
        }

        return result;
    }


    /**
     * Gives back the items that were taken before the completion failed.
     * @param result Challenge result.
     */
    private void returnRemovedItems(ChallengeResult result)
    {
        if (result.removedItems != null)
        {
            result.removedItems.forEach((item, amount) ->
            {
                ItemStack returnItem = item.clone();
                returnItem.setAmount(amount);
                this.giveItem(this.user, returnItem);
            });
        }
    }


    /**
     * Adds the item to the inventory, or drops it if there is no space.
     * @param recipient User who receives the item.
     * @param item Item that is given. It may be changed.
     */
    private void giveItem(User recipient, ItemStack item)
    {
        recipient.getInventory().addItem(item).forEach((k, v) ->
            recipient.getWorld().dropItem(recipient.getLocation(), v));
    }


    /**
     * Gives copies of the reward items.
     * @param recipient User who receives the items.
     * @param rewards Reward items.
     */
    private void giveItems(User recipient, List<ItemStack> rewards)
    {
        for (ItemStack reward : rewards)
        {
            // Clone is necessary because otherwise it will change reward itemstack amount.
            this.giveItem(recipient, reward.clone());
        }
    }


    /**
     * Gives the money and experience rewards.
     * @param recipient User who receives the rewards.
     * @param money Amount of money.
     * @param experience Amount of experience.
     */
    private void giveMoneyAndExperience(User recipient, double money, int experience)
    {
        if (this.addon.isEconomyProvided())
        {
            this.addon.getEconomyProvider().deposit(recipient, money);
        }

        recipient.getPlayer().giveExp(experience);
    }


    /**
     * Gives the rewards for completing the challenge the first time and announces it.
     * @param result Challenge result.
     */
    private void giveFirstTimeRewards(ChallengeResult result)
    {
        // Roll the reward chance once for all recipients and item types
        boolean rewardSuccess = this.shouldRewardItems();

        // Reward every recipient (all present members for a team challenge, else just the user).
        for (User recipient : this.getRewardRecipients())
        {
            if (rewardSuccess)
            {
                this.giveItems(recipient, this.challenge.getRewardItems());
                this.giveMoneyAndExperience(recipient,
                        this.challenge.getRewardMoney(), this.challenge.getRewardExperience());
            }

            // Run commands (not gated by reward chance)
            this.runCommands(this.challenge.getRewardCommands(), recipient);
        }

        // Island Level Reward. The island is shared, so this is applied once per
        // completion, not once per team member.
        this.rewardIslandLevel(this.challenge.getRewardIslandLevel());

        // Send message about first completion only if it is completed only once.
        if (result.getFactor() == 1)
        {
            Utils.sendMessage(this.user,
                    this.world, Constants.MESSAGES + "you-completed-challenge", Constants.PARAMETER_VALUE,
                    this.challenge.getFriendlyName());
        }

        // Tell recipients the chance roll failed, so silence is not mistaken for a missing reward.
        if (!rewardSuccess && this.hasFirstTimeRewards())
        {
            this.getRewardRecipients().forEach(recipient -> Utils.sendMessage(recipient,
                    this.world, Constants.MESSAGES + "no-reward-this-time"));
        }

        this.broadcast("name-has-completed-challenge", this.challenge.getFriendlyName());

        // sends title to player on challenge completion
        if (this.addon.getChallengesSettings().isShowCompletionTitle())
        {
            this.user.getPlayer().sendTitle(
                    this.parseChallenge(this.user.getTranslation("challenges.titles.challenge-title"),
                            this.challenge),
                    this.parseChallenge(this.user.getTranslation("challenges.titles.challenge-subtitle"),
                            this.challenge),
                    10, this.addon.getChallengesSettings().getTitleShowtime(), 20);
        }
    }


    /**
     * Gives the rewards for repeating the challenge.
     * @param result Challenge result.
     */
    private void giveRepeatRewards(ChallengeResult result)
    {
        int rewardFactor = result.getFactor() - (result.wasCompleted() ? 0 : 1);

        List<User> missedRecipients = new ArrayList<>();

        // Reward every recipient (all present members for a team challenge, else just the user).
        for (User recipient : this.getRewardRecipients())
        {
            int rewardedCount = this.giveRepeatItems(recipient, rewardFactor);

            if (rewardedCount > 0)
            {
                this.giveMoneyAndExperience(recipient,
                        this.challenge.getRepeatMoneyReward() * rewardedCount,
                        this.challenge.getRepeatExperienceReward() * rewardedCount);
            }
            else if (this.hasRepeatRewards())
            {
                missedRecipients.add(recipient);
            }

            // Run commands (not gated by reward chance)
            for (int i = 0; i < rewardFactor; i++)
            {
                this.runCommands(this.challenge.getRepeatRewardCommands(), recipient);
            }
        }

        // Island Level Repeat Reward. The island is shared, so this is applied once per
        // completion, not once per team member.
        this.rewardIslandLevel(this.challenge.getRepeatIslandLevel() * rewardFactor);

        if (result.getFactor() > 1)
        {
            Utils.sendMessage(this.user,
                    this.world, Constants.MESSAGES + "you-repeated-challenge-multiple", Constants.PARAMETER_VALUE,
                    this.challenge.getFriendlyName(), "[count]", Integer.toString(result.getFactor()));
        }
        else
        {
            Utils.sendMessage(this.user,
                    this.world, Constants.MESSAGES + "you-repeated-challenge", Constants.PARAMETER_VALUE,
                    this.challenge.getFriendlyName());
        }

        // Tell recipients whose every roll failed, so silence is not mistaken for a missing reward.
        missedRecipients.forEach(recipient -> Utils.sendMessage(recipient,
                this.world, Constants.MESSAGES + "no-reward-this-time"));
    }


    /**
     * Gives the repeat item rewards. One roll per completion instance gates that instance's item,
     * money and XP rewards together. With the default chance of 100 every roll succeeds.
     * @param recipient User who receives the items.
     * @param rewardFactor Number of completions.
     * @return number of completions whose roll succeeded.
     */
    private int giveRepeatItems(User recipient, int rewardFactor)
    {
        int rewardedCount = 0;

        for (int i = 0; i < rewardFactor; i++)
        {
            if (this.shouldRewardItems())
            {
                rewardedCount++;
                this.giveItems(recipient, this.challenge.getRepeatItemReward());
            }
        }

        return rewardedCount;
    }


    /**
     * Gives the rewards for completing the level and announces it.
     * @param level Completed level.
     */
    private void giveLevelRewards(ChallengeLevel level)
    {
        this.giveItems(this.user, level.getRewardItems());
        this.giveMoneyAndExperience(this.user, level.getRewardMoney(), level.getRewardExperience());

        // Island Level Reward
        this.rewardIslandLevel(level.getRewardIslandLevel());

        // Run commands
        this.runCommands(level.getRewardCommands());

        Utils.sendMessage(this.user,
                this.world, Constants.MESSAGES + "you-completed-level", Constants.PARAMETER_VALUE,
                level.getFriendlyName());

        this.broadcast("name-has-completed-level", level.getFriendlyName());

        // sends title to player on level completion
        if (this.addon.getChallengesSettings().isShowCompletionTitle())
        {
            this.user.getPlayer().sendTitle(
                    this.parseLevel(this.user.getTranslation("challenges.titles.level-title"), level),
                    this.parseLevel(this.user.getTranslation("challenges.titles.level-subtitle"), level),
                    10, this.addon.getChallengesSettings().getTitleShowtime(), 20);
        }
    }


    /**
     * Tells everybody online what the user completed, if broadcasts are enabled.
     * @param message Message key.
     * @param value Name of the completed challenge or level.
     */
    private void broadcast(String message, String value)
    {
        if (this.addon.getChallengesSettings().isBroadcastMessages())
        {
            Bukkit.getOnlinePlayers().stream().
            map(User::getInstance).forEach(onlineUser -> Utils.sendMessage(onlineUser,
                    this.world,
                    Constants.MESSAGES + message,
                    Constants.PARAMETER_NAME, this.user.getName(),
                    Constants.PARAMETER_VALUE, value));
        }
    }


    /**
     * Checks if rewards should be given based on the challenge's reward chance.
     * This method is protected to allow testing frameworks to override it.
     * @return true if rewards should be given, false otherwise
     */
    protected boolean shouldRewardItems()
    {
        int chance = this.challenge.getRewardChance();
        if (chance >= 100)
        {
            return true;
        }
        if (chance <= 0)
        {
            return false;
        }
        return this.random.nextInt(100) < chance;
    }


    /**
     * @return true if the challenge has any first-time rewards that are gated by the reward chance.
     */
    private boolean hasFirstTimeRewards()
    {
        return !this.challenge.getRewardItems().isEmpty() ||
                this.challenge.getRewardExperience() > 0 ||
                this.challenge.getRewardMoney() > 0;
    }


    /**
     * @return true if the challenge has any repeat rewards that are gated by the reward chance.
     */
    private boolean hasRepeatRewards()
    {
        return !this.challenge.getRepeatItemReward().isEmpty() ||
                this.challenge.getRepeatExperienceReward() > 0 ||
                this.challenge.getRepeatMoneyReward() > 0;
    }


    /**
     * This method increases the completing user's island level via the Level addon.
     * Does nothing if the Level addon is not present or the reward is 0.
     * @param reward Number of island levels to add.
     */
    private void rewardIslandLevel(long reward)
    {
        if (this.addon.isLevelProvided() && reward != 0)
        {
            world.bentobox.level.Level levelAddon = this.addon.getLevelAddon();
            levelAddon.setIslandLevel(this.world, this.user.getUniqueId(),
                    levelAddon.getIslandLevel(this.world, this.user.getUniqueId()) + reward);
        }
    }


    /**
     * This method fulfills all challenge type requirements, that is not fulfilled yet.
     * @param result Challenge Results
     */
    private void fullFillRequirements(ChallengeResult result)
    {
        switch (this.challenge.getChallengeType())
        {
        case ISLAND_TYPE -> this.removeIslandRequirements(result);
        case INVENTORY_TYPE -> this.takeRequiredItems(result);
        case OTHER_TYPE -> this.takeOtherRequirements();
        case STATISTIC_TYPE -> this.reduceStatistics(result.getFactor());
        }
    }


    /**
     * Removes the required entities and blocks from the island, if the challenge is set to do it.
     * @param result Challenge Results
     */
    private void removeIslandRequirements(ChallengeResult result)
    {
        IslandRequirements requirements = this.challenge.getRequirements();

        if (result.meetsRequirements &&
                requirements.isRemoveEntities() &&
                !requirements.getRequiredEntities().isEmpty())
        {
            this.removeEntities(result.entities, result.getFactor());
        }

        if (result.meetsRequirements &&
                requirements.isRemoveBlocks() &&
                !requirements.getRequiredBlocks().isEmpty())
        {
            this.removeBlocks(result.blocks, result.getFactor());
        }
    }


    /**
     * Takes the required items from the user or the team, if the challenge is set to do it.
     * @param result Challenge Results
     */
    private void takeRequiredItems(ChallengeResult result)
    {
        if (!this.getInventoryRequirements().isTakeItems())
        {
            return;
        }

        // Team challenges: re-check presence at fulfilment so the gate cannot be passed and
        // then dodged before the cost is taken. No items are removed yet at this point.
        if (this.challenge.isTeamChallenge() && !this.hasRequiredTeamPresence())
        {
            result.meetsRequirements = false;
        }
        else if (this.challenge.isTeamChallenge() && this.challenge.isPerMember())
        {
            this.removeItemsPerMember(result.requiredItems);
        }
        else if (this.challenge.isTeamChallenge() && this.challenge.isAggregateTeam())
        {
            this.removeItemsAggregate(result.requiredItems, result.getFactor());
        }
        else
        {
            int sumEverything = result.requiredItems.stream().
                    mapToInt(itemStack -> itemStack.getAmount() * result.getFactor()).
                    sum();

            Map<ItemStack, Integer> removedItems =
                    this.removeItems(result.requiredItems, result.getFactor());

            int removedAmount = removedItems.values().stream().mapToInt(num -> num).sum();

            // Something is not removed.
            if (sumEverything != removedAmount) {
                Utils.sendMessage(this.user,
                        this.world,
                        Constants.ERRORS + "cannot-remove-items");

                result.removedItems = removedItems;
                result.meetsRequirements = false;
            }
        }
    }


    /**
     * Takes the required money and experience, if the challenge is set to do it.
     */
    private void takeOtherRequirements()
    {
        OtherRequirements requirements = this.challenge.getRequirements();

        if (this.addon.isEconomyProvided() && requirements.isTakeMoney()) {
            this.addon.getEconomyProvider().withdraw(this.user, requirements.getRequiredMoney());
        }

        if (requirements.isTakeExperience() && this.user.getPlayer().getGameMode() != GameMode.CREATIVE) {
            // Cannot take anything from creative game mode.
            this.user.getPlayer().setTotalExperience(
                    this.user.getPlayer().getTotalExperience() - requirements.getRequiredExperience());
        }
    }


    /**
     * Reduces the required statistics, if the challenge is set to do it.
     * @param factor times that the challenge is completed.
     */
    private void reduceStatistics(int factor)
    {
        StatisticRequirements requirements = this.challenge.getRequirements();

        for (StatisticRec s : requirements.getRequiredStatistics()) {
            if (Boolean.TRUE.equals(s.reduceStatistic()) && s.statistic() != null) {
                // Start to remove from player who called the completion.
                int removeAmount = this.reduceStatistic(this.user.getPlayer(), s, factor * s.amount());

                // If challenges are in sync with all island members, then punish others too.
                if (this.addon.getChallengesSettings().isStoreAsIslandData())
                {
                    Island island = this.addon.getIslands().getIsland(this.world, this.user);

                    if (island == null) {
                        // hmm
                        return;
                    }

                    this.reduceMemberStatistics(island, s, removeAmount);
                }
            }
        }
    }


    /**
     * Reduces the statistic of the other online island members until the whole amount is removed.
     * @param island Island of the user.
     * @param s Statistic requirement.
     * @param removeAmount Amount that is left to remove.
     */
    private void reduceMemberStatistics(Island island, StatisticRec s, int removeAmount)
    {
        for (UUID member : island.getMemberSet())
        {
            if (removeAmount <= 0)
            {
                return;
            }

            Player player = Bukkit.getPlayer(member);

            // cannot punish null or player who already was punished.
            if (player != null && player != this.user.getPlayer())
            {
                removeAmount = this.reduceStatistic(player, s, removeAmount);
            }
        }
    }


    /**
     * Reduces the statistic of the player, but not below zero.
     * @param player Player whose statistic is reduced.
     * @param s Statistic requirement.
     * @param removeAmount Amount to remove.
     * @return amount that could not be removed from this player.
     */
    private int reduceStatistic(Player player, StatisticRec s, int removeAmount)
    {
        int current;

        switch (s.statistic().getType())
        {
        case UNTYPED -> {
            current = player.getStatistic(s.statistic());
            player.setStatistic(s.statistic(), Math.max(0, current - removeAmount));
        }
        case ITEM, BLOCK -> {
            if (s.material() == null) {
                // Just a sanity check. Material cannot be null at this point of code.
                return 0;
            }

            current = player.getStatistic(s.statistic(), s.material());
            player.setStatistic(s.statistic(), s.material(), Math.max(0, current - removeAmount));
        }
        case ENTITY -> {
            if (s.entity() == null) {
                // Just a sanity check. Entity cannot be null at this point of code.
                return 0;
            }

            current = player.getStatistic(s.statistic(), s.entity());
            player.setStatistic(s.statistic(), s.entity(), Math.max(0, current - removeAmount));
        }
        default -> {
            return removeAmount;
        }
        }

        return Math.max(0, removeAmount - current);
    }


    /**
     * Checks if a challenge can be completed or not
     * It returns ChallengeResult.
     * @param maxTimes - times that user wanted to complete
     */
    private ChallengeResult checkIfCanCompleteChallenge(int maxTimes)
    {
        if (!this.isAvailableHere(maxTimes) || !this.isCompletionLeft() || !this.isUserAllowed())
        {
            // Error message is already sent.
            return emptyResult;
        }

        int times = this.getAvailableCompletionTimes(maxTimes);

        ChallengeResult result = switch (this.challenge.getChallengeType())
        {
        case INVENTORY_TYPE -> this.checkInventory(times);
        case ISLAND_TYPE -> this.checkSurrounding(times);
        case OTHER_TYPE -> this.checkOthers(times);
        case STATISTIC_TYPE -> this.checkStatistic(times);
        };

        // Mark if challenge is completed.
        if (result.isMeetsRequirements())
        {
            result.setCompleted(this.manager.isChallengeComplete(this.user, this.world, this.challenge));
        }

        return result;
    }


    /**
     * Checks if the challenge can be completed at the place where the user is. Sends the error
     * message if it cannot.
     * @param maxTimes - times that user wanted to complete
     * @return true if the challenge is available.
     */
    private boolean isAvailableHere(int maxTimes)
    {
        String error = null;

        // Check the world
        if (!this.challenge.isDeployed())
        {
            error = Constants.ERRORS + "not-deployed";
        }
        else if (maxTimes < 1)
        {
            error = Constants.ERRORS + "not-valid-integer";
        }
        else if (Util.getWorld(this.world) != Util.getWorld(this.user.getWorld()) ||
                !this.challenge.matchGameMode(Utils.getGameMode(this.world)))
        {
            error = "general.errors.wrong-world";
        }
        // Player is not on island
        else if (ChallengesAddon.CHALLENGES_WORLD_PROTECTION.isSetForWorld(this.world) &&
                !this.addon.getIslands().locationIsOnIsland(this.user.getPlayer(), this.user.getLocation()))
        {
            error = Constants.ERRORS + "not-on-island";
        }
        // Check player permission
        else if (!this.addon.getIslands().getIslandAt(this.user.getLocation()).
                map(i -> i.isAllowed(this.user, ChallengesAddon.CHALLENGES_ISLAND_PROTECTION)).orElse(false))
        {
            error = Constants.ERRORS + "no-rank";
        }

        return this.passes(error);
    }


    /**
     * Checks if the user has unlocked the challenge and may still complete it. Sends the error
     * message if not.
     * @return true if the challenge can be completed.
     */
    private boolean isCompletionLeft()
    {
        // Check if user has unlocked challenges level.
        if (!this.challenge.getLevel().equals(ChallengesManager.FREE) &&
                !this.manager.isLevelUnlocked(this.user, this.world, this.manager.getLevel(this.challenge.getLevel())))
        {
            return this.passes(Constants.ERRORS + "challenge-level-not-available");
        }

        // Check max times and repeatability
        boolean isUsedUp = this.challenge.isRepeatable() ?
                this.challenge.getMaxTimes() > 0 &&
                this.manager.getChallengeTimes(this.user, this.world, this.challenge) >= this.challenge.getMaxTimes() :
                this.manager.isChallengeComplete(this.user, this.world, this.challenge);

        if (isUsedUp)
        {
            return this.passes(Constants.ERRORS + "not-repeatable");
        }

        // Check if timeout is not broken
        if (this.manager.isBreachingTimeOut(this.user, this.world, this.challenge))
        {
            long missing = this.manager.getLastCompletionDate(this.user, this.world, challenge) +
                    this.challenge.getTimeout() - System.currentTimeMillis();

            return this.passes(Constants.ERRORS + "timeout",
                    "[timeout]", Utils.parseDuration(Duration.ofMillis(this.challenge.getTimeout()), this.user),
                    "[wait-time]", Utils.parseDuration(Duration.ofMillis(missing), this.user));
        }

        return true;
    }


    /**
     * Checks the environment, permissions and team presence. Sends the error message if the user
     * does not meet them.
     * @return true if the user can complete the challenge.
     */
    private boolean isUserAllowed()
    {
        // Check environment
        if (!this.challenge.getEnvironment().isEmpty() &&
                !this.challenge.getEnvironment().contains(this.user.getWorld().getEnvironment()))
        {
            return this.passes(Constants.ERRORS + "wrong-environment");
        }

        // Check permission
        if (!this.checkPermissions())
        {
            return this.passes(Constants.ERRORS + "no-permission");
        }

        // Check team presence gate for team challenges. It sends the error message itself.
        return !this.challenge.isTeamChallenge() || this.hasRequiredTeamPresence();
    }


    /**
     * Sends the error message to the user, if there is one.
     * @param error Translation key of the error, or null if everything is fine.
     * @param parameters Translation parameters.
     * @return true if there is no error.
     */
    private boolean passes(@Nullable String error, String... parameters)
    {
        if (error == null)
        {
            return true;
        }

        Utils.sendMessage(this.user, this.world, error, parameters);
        return false;
    }


    /**
     * This method checks if user has all required permissions.
     * @return true if user has all required permissions, otherwise false.
     */
    private boolean checkPermissions()
    {
        return this.challenge.getRequirements().getRequiredPermissions().isEmpty() ||
                this.challenge.getRequirements().getRequiredPermissions().stream()
                .allMatch(s -> this.user.hasPermission(s));
    }


    /**
     * This method checks if it is possible to complete maxTimes current challenge by
     * challenge constraints and already completed times.
     * @param vantedTimes How many times user wants to complete challenge
     * @return how many times user is able complete challenge by its constraints.
     */
    private int getAvailableCompletionTimes(int vantedTimes)
    {
        if (!this.challenge.isRepeatable() || this.challenge.getTimeout() > 0)
        {
            // Challenge is not repeatable
            vantedTimes = 1;
        }
        else if (this.challenge.getMaxTimes() > 0)
        {
            // Challenge has limitations
            long availableTimes = this.challenge.getMaxTimes() - this.manager.getChallengeTimes(this.user, this.world, this.challenge);

            if (availableTimes < vantedTimes)
            {
                vantedTimes = (int) availableTimes;
            }
        }

        return vantedTimes;
    }


    /**
     * This method runs all commands from command list for the completing user.
     * @param commands List of commands that must be performed.
     */
    private void runCommands(List<String> commands)
    {
        this.runCommands(commands, this.user);
    }


    /**
     * This method runs all commands from command list for the given recipient. For team challenges
     * the reward commands are run once per present member so that {@code [player]} / {@code [SELF]}
     * resolve to each member in turn.
     * @param commands List of commands that must be performed.
     * @param recipient User the commands are run for.
     */
    private void runCommands(List<String> commands, User recipient)
    {
        // Ignore commands with this perm
        if (recipient.hasPermission(this.permissionPrefix + "command.challengeexempt") && !recipient.isOp())
        {
            return;
        }

        final Island island = this.addon.getIslandsManager().getIsland(this.world, recipient);
        final String owner = island == null ? "" : this.addon.getPlayers().getName(island.getOwner());
        final String islandName = island == null || island.getName() == null ? "" : island.getName();

        for (String cmd : commands)
        {
            this.runSingleCommand(cmd, recipient, owner, islandName);
        }
    }


    /**
     * Runs a single reward command, substituting player / owner / island-name placeholders.
     * Commands prefixed with {@code [SELF]} are performed by the recipient; others run from console.
     *
     * @param cmd the command line
     * @param recipient user the command is run for / as
     * @param owner island owner name for the {@code [owner]} placeholder
     * @param islandName island name for the {@code [name]} placeholder
     */
    private void runSingleCommand(String cmd, User recipient, String owner, String islandName)
    {
        boolean self = cmd.startsWith("[SELF]");

        if (self)
        {
            this.addon.log("Running command '" + cmd + "' as " + recipient.getName());
            cmd = cmd.substring(6);
        }

        final String parsed = cmd.
                replaceAll(Constants.ESC + Constants.PARAMETER_PLAYER, recipient.getName()).
                replaceAll(Constants.ESC + Constants.PARAMETER_OWNER, owner).
                replaceAll(Constants.ESC + Constants.PARAMETER_NAME, islandName).
                trim();

        try
        {
            boolean success = self ?
                    recipient.performCommand(parsed) :
                    this.addon.getServer().dispatchCommand(this.addon.getServer().getConsoleSender(), parsed);

            if (!success)
            {
                this.showError(parsed);
            }
        }
        catch (Exception _)
        {
            this.showError(parsed);
        }
    }


    /**
     * Reward recipients for this challenge. For a team challenge every online member is rewarded
     * (X1 - closes the leech where one member profits from the team's contributions); otherwise
     * only the completing user.
     * @return list of users to reward.
     */
    private List<User> getRewardRecipients()
    {
        if (this.challenge.isTeamChallenge())
        {
            List<User> recipients = this.getOnlineTeamMembers().stream().
                    map(User::getInstance).
                    toList();

            if (!recipients.isEmpty())
            {
                return recipients;
            }
        }

        return Collections.singletonList(this.user);
    }


    /**
     * Throws error message.
     * @param cmd Error message that appear after failing some command.
     */
    private void showError(final String cmd)
    {
        this.addon.getLogger().severe("Problem executing command executed by player - skipping!");
        this.addon.getLogger().severe(() -> "Command was : " + cmd);
    }


    // ---------------------------------------------------------------------
    // Section: Inventory Challenge
    // ---------------------------------------------------------------------


    /**
     * Checks if a inventory challenge can be completed or not
     * It returns ChallengeResult.
     * @param maxTimes - times that user wanted to complete
     */
    private ChallengeResult checkInventory(int maxTimes)
    {
        if (maxTimes <= 0)
        {
            return emptyResult;
        }

        // Team challenge variants.
        if (this.challenge.isTeamChallenge() && this.challenge.isPerMember())
        {
            return this.checkInventoryPerMember();
        }

        if (this.challenge.isTeamChallenge() && this.challenge.isAggregateTeam())
        {
            return this.checkInventoryAggregate(maxTimes);
        }

        // Run through inventory
        List<ItemStack> requiredItems;

        // Players in creative game mode has got all items. No point to search for them.
        if (this.user.getPlayer().getGameMode() != GameMode.CREATIVE)
        {
            requiredItems = Utils.groupEqualItems(this.getInventoryRequirements().getRequiredItems(),
                    this.getInventoryRequirements().getIgnoreMetaData());

            // Check if all required items are in players inventory.
            for (ItemStack required : requiredItems)
            {
                int numInInventory = this.countInInventory(this.user.getPlayer(), required);

                if (numInInventory < required.getAmount())
                {
                    Utils.sendMessage(this.user, this.world, Constants.ERRORS + "not-enough-items",
                            "[items]", Utils.prettifyObject(required, this.user));
                    return emptyResult;
                }

                maxTimes = Math.min(maxTimes, numInInventory / required.getAmount());
            }
        }
        else
        {
            requiredItems = Collections.emptyList();
            // Set maxTime to 2, to not crash client when completing 2147483647 times.
            maxTimes = 2;
        }

        // Return the result
        return new ChallengeResult().
                setMeetsRequirements().
                setCompleteFactor(maxTimes).
                setRequiredItems(requiredItems);
    }


    /**
     * Checks a Pooled Tribute style challenge: the required items are summed across all online
     * team members. A single member holding everything is allowed by design.
     *
     * @param maxTimes requested completion count
     * @return ChallengeResult
     */
    private ChallengeResult checkInventoryAggregate(int maxTimes)
    {
        List<Player> members = this.getOnlineTeamMembers();

        List<ItemStack> requiredItems = Utils.groupEqualItems(
                this.getInventoryRequirements().getRequiredItems(),
                this.getInventoryRequirements().getIgnoreMetaData());

        for (ItemStack required : requiredItems)
        {
            int total = members.stream().mapToInt(p -> this.countInInventory(p, required)).sum();

            if (total < required.getAmount())
            {
                Utils.sendMessage(this.user, this.world, Constants.ERRORS + "not-enough-items",
                        "[items]", Utils.prettifyObject(required, this.user));
                return emptyResult;
            }

            maxTimes = Math.min(maxTimes, total / required.getAmount());
        }

        return new ChallengeResult().
                setMeetsRequirements().
                setCompleteFactor(maxTimes).
                setRequiredItems(requiredItems);
    }


    /**
     * Checks a Roll Call Feast style challenge: every online member must individually hold their
     * share of each required item, where the configured amount is the team total and the share is
     * {@code ceil(amount / presentCount)}.
     *
     * @return ChallengeResult
     */
    private ChallengeResult checkInventoryPerMember()
    {
        List<Player> members = this.getOnlineTeamMembers();
        int presentCount = members.size();

        List<ItemStack> requiredItems = Utils.groupEqualItems(
                this.getInventoryRequirements().getRequiredItems(),
                this.getInventoryRequirements().getIgnoreMetaData());

        for (ItemStack required : requiredItems)
        {
            int share = TeamChallengeUtils.perMemberShare(required.getAmount(), presentCount);

            for (Player member : members)
            {
                if (this.countInInventory(member, required) < share)
                {
                    Utils.sendMessage(this.user, this.world, Constants.ERRORS + "member-missing-share",
                            Constants.PARAMETER_NAME, member.getName(),
                            Constants.PARAMETER_AMOUNT, String.valueOf(share),
                            Constants.PARAMETER_ITEM, Utils.prettifyObject(required, this.user));
                    return emptyResult;
                }
            }
        }

        // Per-member challenges complete exactly once.
        return new ChallengeResult().
                setMeetsRequirements().
                setCompleteFactor(1).
                setRequiredItems(requiredItems);
    }


    /**
     * Removes items from a user's inventory
     * @param requiredItemList - a list of item stacks to be removed
     * @param factor - factor for required items.
     */
    Map<ItemStack, Integer> removeItems(List<ItemStack> requiredItemList, int factor)
    {
        Map<ItemStack, Integer> removed = new HashMap<>();

        for (ItemStack required : requiredItemList)
        {
            int amountToBeRemoved = required.getAmount() * factor;

            // Use helper method that handles ignore-metadata logic including potion types.
            List<ItemStack> itemsInInventory = Arrays.stream(user.getInventory().getContents()).
                    filter(Objects::nonNull).
                    filter(i -> itemsMatch(i, required, this.getInventoryRequirements().getIgnoreMetaData())).
                    toList();

            for (ItemStack itemStack : itemsInInventory)
            {
                if (amountToBeRemoved > 0)
                {
                    ItemStack dummy = itemStack.clone();
                    dummy.setAmount(1);

                    // Remove either the full amount or the remaining amount
                    if (itemStack.getAmount() >= amountToBeRemoved)
                    {
                        itemStack.setAmount(itemStack.getAmount() - amountToBeRemoved);
                        removed.merge(dummy, amountToBeRemoved, Integer::sum);
                        amountToBeRemoved = 0;
                    }
                    else
                    {
                        removed.merge(dummy, itemStack.getAmount(), Integer::sum);
                        amountToBeRemoved -= itemStack.getAmount();
                        itemStack.setAmount(0);
                    }
                }
            }

            if (amountToBeRemoved > 0)
            {
                this.addon.logError("Could not remove " + amountToBeRemoved + " of " + required.getType() +
                        " from player's inventory!");
            }
        }

        return removed;
    }


    /**
     * Removes the required items across online team members using the Option A water-level split
     * (equal absolute contribution). Used by Pooled Tribute (aggregate) challenges.
     *
     * @param requiredItemList grouped required items
     * @param factor completion factor
     */
    private void removeItemsAggregate(List<ItemStack> requiredItemList, int factor)
    {
        List<Player> members = this.getOnlineTeamMembers();

        for (ItemStack required : requiredItemList)
        {
            int need = required.getAmount() * factor;

            int[] holdings = members.stream().
                    mapToInt(p -> this.countInInventory(p, required)).
                    toArray();

            int[] take = TeamChallengeUtils.waterLevelSplit(holdings, need);

            for (int i = 0; i < members.size(); i++)
            {
                if (take[i] > 0)
                {
                    this.removeFromInventory(members.get(i), required, take[i]);
                }
            }
        }
    }


    /**
     * Removes the per-member share of each required item from every online team member. Used by
     * Roll Call Feast (per-member) challenges. Each member pays {@code ceil(amount / presentCount)}.
     *
     * @param requiredItemList grouped required items
     */
    private void removeItemsPerMember(List<ItemStack> requiredItemList)
    {
        List<Player> members = this.getOnlineTeamMembers();
        int presentCount = members.size();

        for (ItemStack required : requiredItemList)
        {
            int share = TeamChallengeUtils.perMemberShare(required.getAmount(), presentCount);

            for (Player member : members)
            {
                this.removeFromInventory(member, required, share);
            }
        }
    }


    // ---------------------------------------------------------------------
    // Section: Island Challenge
    // ---------------------------------------------------------------------


    /**
     * Checks if a island challenge can be completed or not
     * It returns ChallengeResult.
     * @param factor - times that user wanted to complete
     */
    private ChallengeResult checkSurrounding(int factor)
    {
        if (factor <= 0 || !this.isInRequiredBiome())
        {
            return emptyResult;
        }

        // Init location in player position.
        BoundingBox boundingBox = this.user.getPlayer().getBoundingBox().clone();

        // Expand position with search radius. Unless someone sets search radius larger than island
        // range. In this situation use island range.
        int distance = this.addon.getPlugin().getIWM().getIslandDistance(this.world);

        IslandRequirements requirements = this.challenge.getRequirements();

        if (requirements.getSearchRadius() < distance + 1)
        {
            distance = requirements.getSearchRadius();
        }

        boundingBox.expand(distance);

        if (ChallengesAddon.CHALLENGES_WORLD_PROTECTION.isSetForWorld(this.world) &&
                !this.fitToIsland(boundingBox, distance))
        {
            return emptyResult;
        }

        ChallengeResult result = this.searchForEntities(requirements.getRequiredEntities(), factor, boundingBox);
        // Each search returns a new result, so remember the entities that may have to be removed.
        final Queue<Entity> requiredEntities = result.entities;

        // For Material tags
        if (result.isMeetsRequirements() && !requirements.getRequiredMaterialTags().isEmpty()) {
            result = this.searchForMaterialTags(requirements.getRequiredMaterialTags(), result.getFactor(), boundingBox);
        }

        // For EntityType tags
        if (result.isMeetsRequirements() && !requirements.getRequiredEntityTypeTags().isEmpty()) {
            result = this.searchForEntityTypeTags(requirements.getRequiredEntityTypeTags(), result.getFactor(), boundingBox);
        }
        if (result.isMeetsRequirements() && !requirements.getRequiredBlocks().isEmpty())
        {
            // Search for items only if entities found
            result = this.searchForBlocks(requirements.getRequiredBlocks(), result.getFactor(), boundingBox);
        }

        // The empty result is shared, so it must not be changed.
        return result.isMeetsRequirements() ? result.setEntityQueue(requiredEntities) : result;
    }


    /**
     * Checks if the user stands in one of the required biomes. Sends the error message if not.
     * @return true if the biome is fine or none is required.
     */
    private boolean isInRequiredBiome()
    {
        Set<String> requiredBiomes = this.getIslandRequirements().getRequiredBiomes();

        if (requiredBiomes.isEmpty())
        {
            return true;
        }

        String currentBiome = this.user.getLocation().getBlock().getBiome().getKey().toString();

        return this.passes(requiredBiomes.contains(currentBiome) ? null : Constants.ERRORS + "wrong-biome",
                "[biome]", Utils.prettifyBiome(currentBiome));
    }


    /**
     * Adjusts the search area to the island. Players should not be able to complete challenge if
     * they stay near island with required blocks.
     * @param boundingBox Search area that is changed.
     * @param distance Search distance.
     * @return false if the area cannot be used.
     */
    private boolean fitToIsland(BoundingBox boundingBox, int distance)
    {
        Island island = this.addon.getIslands().getIsland(this.world, this.user);

        if (island == null) {
            // Just in case. Should never hit because there is a check if the player is on this island further up
            return false;
        }

        if (boundingBox.getMinX() < island.getMinX())
        {
            boundingBox.expand(BlockFace.EAST, Math.abs(island.getMinX() - boundingBox.getMinX()));
        }

        if (boundingBox.getMinZ() < island.getMinZ())
        {
            boundingBox.expand(BlockFace.NORTH, Math.abs(island.getMinZ() - boundingBox.getMinZ()));
        }

        int range = island.getRange();

        if (boundingBox.getMaxX() > island.getMaxX())
        {
            boundingBox.expand(BlockFace.WEST, Math.abs(boundingBox.getMaxX() - island.getMaxX()));
        }

        if (boundingBox.getMaxZ() > island.getMaxZ())
        {
            boundingBox.expand(BlockFace.SOUTH, Math.abs(boundingBox.getMaxZ() - island.getMaxZ()));
        }

        // Protection code. Do not allow to select too large region for completing challenge.
        if (boundingBox.getWidthX() > distance * 2 + 3 ||
                boundingBox.getWidthZ() > distance * 2 + 3 || boundingBox.getHeight() > distance * 2 + 3)
        {
            this.addon.logError("BoundingBox is larger than SearchRadius. " +
                    " | BoundingBox: " + boundingBox +
                    " | Search Distance: " + this.getIslandRequirements().getSearchRadius() +
                    " | Location: " + this.user.getLocation() +
                    " | Center: " + island.getCenter() +
                    " | Range: " + range);

            return false;
        }

        return true;
    }


    /**
     * Visits every block position in the area until the visitor is done.
     * @param boundingBox Area that must be visited.
     * @param visitor Visitor that returns true when it does not need more positions.
     * @return true if the visitor was done before the end.
     */
    private static boolean visitPositions(BoundingBox boundingBox, PositionVisitor visitor)
    {
        for (int x = (int) boundingBox.getMinX(); x <= boundingBox.getMaxX(); x++) {
            for (int y = (int) boundingBox.getMinY(); y <= boundingBox.getMaxY(); y++) {
                for (int z = (int) boundingBox.getMinZ(); z <= boundingBox.getMaxZ(); z++) {
                    if (visitor.visit(x, y, z)) {
                        return true;
                    }
                }
            }
        }

        return false;
    }


    /**
     * Counts a found element.
     * @param key Element type.
     * @param found Counts of the found elements.
     * @param missing Counts of the elements that are still missing. Completed ones are removed.
     */
    private static <K> void countFound(K key, Map<K, Integer> found, Map<K, Integer> missing)
    {
        found.merge(key, 1, Integer::sum);

        // Remove one
        missing.computeIfPresent(key, (k, amount) -> amount - 1);
        // Remove any that have an amount of 0
        missing.entrySet().removeIf(entry -> entry.getValue() <= 0);
    }


    /**
     * Calculates how many times the found elements are enough.
     * @param factor Wanted completion count.
     * @param found Counts of the found elements.
     * @param required Counts for one completion.
     * @return minimal completion count.
     */
    private static <K> int getCompletionCount(int factor, Map<K, Integer> found, Map<K, Integer> required)
    {
        int count = factor;

        if (factor > 1)
        {
            for (Map.Entry<K, Integer> entry : found.entrySet())
            {
                count = Math.min(count, entry.getValue() / required.get(entry.getKey()));
            }
        }

        return count;
    }


    /**
     * Tells the user what is still missing around them.
     * @param missing Counts of the missing elements.
     * @param prettifier Function that returns the name of the element.
     */
    private <K> void sendNotCloseEnough(Map<K, Integer> missing, Function<K, String> prettifier)
    {
        Utils.sendMessage(this.user, this.world, Constants.ERRORS + "not-close-enough", Constants.PARAMETER_NUMBER,
                String.valueOf(this.getIslandRequirements().getSearchRadius()));

        missing.forEach((k, v) -> Utils.sendMessage(this.user, this.world, Constants.YOU_STILL_NEED,
                Constants.PARAMETER_AMOUNT, String.valueOf(v), Constants.PARAMETER_ITEM, prettifier.apply(k)));
    }

    /**
     * Searches for blocks with the required tags in given challenge boundingBox.
     * @param requiredMap Required Tag Map
     * @param factor Requirement multiplier
     * @param boundingBox Bounding box of island challenge
     * @return ChallengeResult
     */
    private ChallengeResult searchForMaterialTags(Map<Tag<Material>, Integer> requiredMap, int factor,
            BoundingBox boundingBox)
    {
        Map<Tag<Material>, Integer> missing = new HashMap<>(requiredMap);
        Map<Tag<Material>, Integer> found = HashMap.newHashMap(requiredMap.size());

        visitPositions(boundingBox, (x, y, z) -> {
            countTags(this.user.getWorld().getBlockAt(x, y, z).getType(), requiredMap, found, missing);

            // Stop as soon as everything is found as no point to search more.
            return missing.isEmpty() && factor == 1;
        });

        return this.getTagResult(requiredMap, factor, found, missing);
    }


    /**
     * Searches for entities with the required tags in given challenge boundingBox. Every entity is
     * counted once for each tag that it has.
     * @param requiredMap Required Tag Map
     * @param factor Requirement multiplier
     * @param boundingBox Bounding box of island challenge
     * @return ChallengeResult
     */
    private ChallengeResult searchForEntityTypeTags(Map<Tag<EntityType>, Integer> requiredMap, int factor,
            BoundingBox boundingBox)
    {
        Map<Tag<EntityType>, Integer> missing = new HashMap<>(requiredMap);
        Map<Tag<EntityType>, Integer> found = HashMap.newHashMap(requiredMap.size());

        this.user.getWorld().getNearbyEntities(boundingBox).
                forEach(entity -> countTags(entity.getType(), requiredMap, found, missing));

        return this.getTagResult(requiredMap, factor, found, missing);
    }


    /**
     * Counts a found element for each required tag that it has.
     * @param element Found element.
     * @param requiredMap Required Tag Map
     * @param found Counts of the found tags.
     * @param missing Counts of the tags that are still missing.
     */
    private static <T extends Keyed> void countTags(T element, Map<Tag<T>, Integer> requiredMap,
            Map<Tag<T>, Integer> found, Map<Tag<T>, Integer> missing)
    {
        requiredMap.keySet().stream().
                filter(tag -> tag.isTagged(element)).
                forEach(tag -> countFound(tag, found, missing));
    }


    /**
     * Creates the result of a tag search. Tells the user what is missing, if anything is.
     * @param requiredMap Required Tag Map
     * @param factor Requirement multiplier
     * @param found Counts of the found tags.
     * @param missing Counts of the tags that are still missing.
     * @return ChallengeResult
     */
    private <T extends Keyed> ChallengeResult getTagResult(Map<Tag<T>, Integer> requiredMap, int factor,
            Map<Tag<T>, Integer> found, Map<Tag<T>, Integer> missing)
    {
        if (missing.isEmpty())
        {
            return new ChallengeResult().setMeetsRequirements().
                    setCompleteFactor(getCompletionCount(factor, found, requiredMap));
        }

        this.sendNotCloseEnough(missing, tag -> Utils.prettifyObject(tag, this.user));

        return emptyResult;
    }


    // Interface to visit block positions. Returns true when no more positions are needed.
    @FunctionalInterface
    private interface PositionVisitor {
        boolean visit(int x, int y, int z);
    }

    /**
     * This method search required blocks in given challenge boundingBox.
     * @param requiredMap RequiredBlock Map.
     * @param factor - requirement multilayer.
     * @param boundingBox Bounding box of island challenge
     * @return ChallengeResult
     */
    private ChallengeResult searchForBlocks(Map<Material, Integer> requiredMap, int factor, BoundingBox boundingBox) {
        if (requiredMap.isEmpty()) {
            return new ChallengeResult().setMeetsRequirements().setCompleteFactor(factor);
        }
        Map<Material, Integer> blocks = new EnumMap<>(requiredMap);
        Map<Material, Integer> blocksFound = new EnumMap<>(Material.class);

        // This queue will contain only blocks with the required type ordered by distance till player.
        Queue<Block> blockFromWorld = new PriorityQueue<>((o1, o2) -> {
            if (o1.getType().equals(o2.getType()) && this.user.getLocation() != null) {
                return Double.compare(o1.getLocation().distance(this.user.getLocation()),
                        o2.getLocation().distance(this.user.getLocation()));
            } else {
                return o1.getType().compareTo(o2.getType());
            }
        });

        visitPositions(boundingBox, (x, y, z) -> {
            Block block = this.user.getWorld().getBlockAt(x, y, z);

            if (!requiredMap.containsKey(block.getType())) {
                return false;
            }

            blockFromWorld.add(block);
            countFound(block.getType(), blocksFound, blocks);

            // Stop as soon as it s empty as no point to search more.
            return blocks.isEmpty() && factor == 1;
        });

        if (blocks.isEmpty()) {
            return new ChallengeResult().setMeetsRequirements()
                    .setCompleteFactor(getCompletionCount(factor, blocksFound, requiredMap))
                    .setBlockQueue(blockFromWorld);
        }

        this.sendNotCloseEnough(blocks, material -> Utils.prettifyObject(material, this.user));

        return emptyResult;
    }


    /**
     * This method search required entities in given radius from user position and entity is inside boundingBox.
     * @param requiredMap RequiredEntities Map.
     * @param factor - requirements multiplier.
     * @param boundingBox Bounding box of island challenge
     * @return ChallengeResult
     */
    private ChallengeResult searchForEntities(Map<EntityType, Integer> requiredMap, int factor,
            BoundingBox boundingBox) {
        if (requiredMap.isEmpty()) {
            return new ChallengeResult().setMeetsRequirements().setCompleteFactor(factor);
        }

        // Collect all entities that could be removed.
        Map<EntityType, Integer> entitiesFound = new EnumMap<>(EntityType.class);
        Map<EntityType, Integer> minimalRequirements = new EnumMap<>(requiredMap);

        // Create queue that contains all required entities ordered by distance till player.
        Queue<Entity> entityQueue = new PriorityQueue<>((o1, o2) -> {
            if (o1.getType().equals(o2.getType()) && this.user.getLocation() != null) {
                return Double.compare(o1.getLocation().distance(this.user.getLocation()),
                        o2.getLocation().distance(this.user.getLocation()));
            } else
            {
                return o1.getType().compareTo(o2.getType());
            }
        });

        user.getWorld().getNearbyEntities(boundingBox).forEach(entity -> {
            // Check if entity is inside challenge bounding box
            if (requiredMap.containsKey(entity.getType()))
            {
                entityQueue.add(entity);

                entitiesFound.merge(entity.getType(), 1, Integer::sum);

                // Look through all the nearby Entities, filtering by type
                minimalRequirements.computeIfPresent(entity.getType(), (reqEntity, amount) -> amount - 1);
                minimalRequirements.entrySet().removeIf(e -> e.getValue() == 0);
            }
        });

        if (minimalRequirements.isEmpty()) {
            if (factor > 1)
            {
                // Calculate minimal completion count.

                for (Map.Entry<EntityType, Integer> entry : entitiesFound.entrySet())
                {
                    factor = Math.min(factor, entry.getValue() / requiredMap.get(entry.getKey()));
                }
            }

            // Kick garbage collector
            entitiesFound.clear();

            return new ChallengeResult().setMeetsRequirements().setCompleteFactor(factor).setEntityQueue(entityQueue);
        }

        minimalRequirements.forEach(
                (reqEnt, amount) -> Utils.sendMessage(this.user, this.world, Constants.YOU_STILL_NEED,
                        Constants.PARAMETER_AMOUNT, String.valueOf(amount), Constants.PARAMETER_ITEM, Utils.prettifyObject(reqEnt, this.user)));

        // Kick garbage collector
        entitiesFound.clear();
        minimalRequirements.clear();
        entityQueue.clear();

        return emptyResult;
    }


    /**
     * This method removes required block and set air instead of it.
     * @param blockQueue Queue with blocks that could be removed
     * @param factor requirement factor for each block type.
     */
    private void removeBlocks(Queue<Block> blockQueue, int factor) {
        Map<Material, Integer> blocks = new EnumMap<>(this.getIslandRequirements().getRequiredBlocks());

        // Increase required blocks by factor.
        blocks.entrySet().forEach(entry -> entry.setValue(entry.getValue() * factor));

        blockQueue.forEach(block -> {
            if (blocks.containsKey(block.getType()))
            {
                blocks.computeIfPresent(block.getType(), (b, amount) -> amount - 1);
                blocks.entrySet().removeIf(en -> en.getValue() <= 0);

                block.setType(Material.AIR);
            }
        });
    }


    /**
     * This method removes required entities.
     * @param entityQueue Queue with entities that could be removed
     * @param factor requirement factor for each entity type.
     */
    private void removeEntities(Queue<Entity> entityQueue, int factor) {
        Map<EntityType, Integer> entities = this.getIslandRequirements().getRequiredEntities().isEmpty()
                ? new EnumMap<>(EntityType.class)
                : new EnumMap<>(this.getIslandRequirements().getRequiredEntities());

        // Increase required entities by factor.
        entities.entrySet().forEach(entry -> entry.setValue(entry.getValue() * factor));

        // Go through entity queue and remove entities that are requried.
        entityQueue.forEach(entity -> {
            if (entities.containsKey(entity.getType())) {
                entities.computeIfPresent(entity.getType(), (reqEntity, amount) -> amount - 1);
                entities.entrySet().removeIf(e -> e.getValue() == 0);
                entity.remove();
            }
        });
    }


    // ---------------------------------------------------------------------
    // Section: Other challenge
    // ---------------------------------------------------------------------


    /**
     * Checks if a other challenge can be completed or not
     * It returns ChallengeResult.
     * @param factor - times that user wanted to complete
     */
    private ChallengeResult checkOthers(int factor) {
        if (factor <= 0) {
            return emptyResult;
        }

        OtherRequirements requirements = this.getOtherRequirements();

        if (!this.hasRequiredMoney(requirements) || !this.hasRequiredExperience(requirements)
                || !this.hasRequiredIslandLevel(requirements) || !this.meetsPapiFormula(requirements)
                || !this.hasRequiredAdvancements(requirements)) {
            // Error message is already sent.
            return emptyResult;
        }

        // calculate factor

        if (this.addon.isEconomyProvided() && requirements.isTakeMoney()) {
            factor = Math.min(factor, (int) (this.addon.getEconomyProvider().getBalance(this.user)
                    / requirements.getRequiredMoney()));
        }

        if (requirements.getRequiredExperience() > 0 && requirements.isTakeExperience()) {
            factor = Math.min(factor,
                    this.user.getPlayer().getTotalExperience() / requirements.getRequiredExperience());
        }

        return new ChallengeResult().setMeetsRequirements().setCompleteFactor(factor);
    }


    /**
     * Checks that the necessary addons are present and the user has enough money.
     */
    private boolean hasRequiredMoney(OtherRequirements requirements)
    {
        if (!this.addon.isLevelProvided() && requirements.getRequiredIslandLevel() != 0
                || !this.addon.isEconomyProvided() && requirements.getRequiredMoney() != 0) {
            return this.passes(Constants.ERRORS + "missing-addon");
        }

        if (this.addon.isEconomyProvided() && requirements.getRequiredMoney() < 0) {
            return this.passes(Constants.INCORRECT);
        }

        if (this.addon.isEconomyProvided()
                && !this.addon.getEconomyProvider().has(this.user, requirements.getRequiredMoney())) {
            return this.passes(Constants.ERRORS + "not-enough-money", Constants.PARAMETER_VALUE,
                    Double.toString(requirements.getRequiredMoney()));
        }

        return true;
    }


    /**
     * Checks that the user has enough experience.
     */
    private boolean hasRequiredExperience(OtherRequirements requirements)
    {
        if (requirements.getRequiredExperience() < 0) {
            return this.passes(Constants.INCORRECT);
        }

        if (this.user.getPlayer().getTotalExperience() < requirements.getRequiredExperience()
                && this.user.getPlayer().getGameMode() != GameMode.CREATIVE) {
            // Players in creative gamemode has infinite amount of EXP.
            return this.passes(Constants.ERRORS + "not-enough-experience",
                    Constants.PARAMETER_VALUE, Integer.toString(requirements.getRequiredExperience()));
        }

        return true;
    }


    /**
     * Checks that the island level is high enough.
     */
    private boolean hasRequiredIslandLevel(OtherRequirements requirements)
    {
        if (this.addon.isLevelProvided() && this.addon.getLevelAddon().getIslandLevel(this.world,
                this.user.getUniqueId()) < requirements.getRequiredIslandLevel()) {
            return this.passes(Constants.ERRORS + "island-level", TextVariables.NUMBER,
                    String.valueOf(requirements.getRequiredIslandLevel()));
        }

        return true;
    }


    /**
     * Checks that the PlaceholderAPI formula is true, if there is one.
     */
    private boolean meetsPapiFormula(OtherRequirements requirements)
    {
        if (this.addon.getPlugin().getHooks().getHook("PlaceholderAPI").isPresent()
                && !requirements.getPapiString().isEmpty()
                && !CheckPapi.evaluate(user.getPlayer(), requirements.getPapiString())) {
            addon.log("FYI:.Challenge failed for " + user.getName() + ". PAPI formula: "
                    + requirements.getPapiString() + " = "
                    + CheckPapi.evaluate(user.getPlayer(), requirements.getPapiString()));
            return this.passes(Constants.INCORRECT);
        }

        return true;
    }


    /**
     * Checks that the user has done all the advancements.
     */
    private boolean hasRequiredAdvancements(OtherRequirements requirements)
    {
        if (requirements.getAdvancements().stream().map(user.getPlayer()::getAdvancementProgress)
                .allMatch(AdvancementProgress::isDone)) {
            return true;
        }

        Utils.sendMessage(this.user, this.world, Constants.INCORRECT);
        user.sendMessage("challenges.gui.buttons.required_advancements.title");
        requirements.getAdvancements().stream().filter(ad -> !user.getPlayer().getAdvancementProgress(ad).isDone())
                .forEach(ad -> Utils.sendMessage(this.user, this.world,
                        "challenges.gui.buttons.advancement_element.name", "[name]",
                        PlainTextComponentSerializer.plainText().serialize(ad.getDisplay().title())));
        return false;
    }

    // ---------------------------------------------------------------------
    // Section: Statistic Challenge
    // ---------------------------------------------------------------------

    /**
     * Checks if a statistic challenge can be completed or not
     * It returns ChallengeResult.
     * @param factor - times that user wanted to complete
     */
    private ChallengeResult checkStatistic(int factor) {
        if (factor <= 0) {
            return emptyResult;
        }

        StatisticRequirements requirements = this.challenge.getRequirements();

        if (requirements.getRequiredStatistics().isEmpty()) {
            // Sanity check.
            return emptyResult;
        }
        // Team aggregate (Combined Effort): sum the increase since baseline across online members.
        boolean teamAggregate = this.challenge.isTeamChallenge() && this.challenge.isAggregateTeam();

        List<ChallengeResult> cr = new ArrayList<>();
        // Check all requirements
        for (StatisticRec s : requirements.getRequiredStatistics()) {

            int currentValue = teamAggregate ? this.teamStatisticDelta(s) : this.currentStatistic(s);

            if (currentValue < s.amount()) {
                this.sendStatisticNotMet(s, currentValue);
            } else {
                factor = s.amount() == 0 ? factor : Math.min(factor, currentValue / s.amount());
                // Store result
                cr.add(new ChallengeResult().setMeetsRequirements().setCompleteFactor(factor));
            }
        }
        // Check results -- there must be some and all must pass
        if (!cr.isEmpty() && cr.stream().allMatch(result -> result.meetsRequirements)) {
            // Return any of them, because they pass
            return cr.getFirst();
        }
        return emptyResult;
    }


    /**
     * Returns the value that the user has gained in the statistic.
     * @param s Statistic requirement.
     * @return statistic value.
     */
    private int currentStatistic(StatisticRec s)
    {
        return switch (Objects.requireNonNull(s.statistic()).getType())
        {
        case UNTYPED -> this.manager.getStatisticData(this.user, this.world, s.statistic());
        case ITEM, BLOCK -> this.manager.getStatisticData(this.user, this.world, s.statistic(), s.material());
        case ENTITY -> this.manager.getStatisticData(this.user, this.world, s.statistic(), s.entity());
        };
    }


    /**
     * Tells the user that the statistic requirement is not met.
     * @param s Statistic requirement.
     * @param currentValue Current value of the statistic.
     */
    private void sendStatisticNotMet(StatisticRec s, int currentValue)
    {
        switch (Objects.requireNonNull(s.statistic()).getType()) {
        case ITEM, BLOCK -> Utils.sendMessage(this.user, this.world, Constants.ERRORS + "requirement-not-met-material",
                TextVariables.NUMBER, String.valueOf(s.amount()), Constants.PARAMETER_STATISTIC,
                Utils.prettifyObject(s.statistic(), this.user), "[material]",
                Utils.prettifyObject(s.material(), this.user), Constants.PARAMETER_VALUE,
                String.valueOf(currentValue));
        case ENTITY -> Utils.sendMessage(this.user, this.world, Constants.ERRORS + "requirement-not-met-entity",
                TextVariables.NUMBER, String.valueOf(s.amount()), Constants.PARAMETER_STATISTIC,
                Utils.prettifyObject(s.statistic(), this.user), "[entity]",
                Utils.prettifyObject(s.entity(), this.user), Constants.PARAMETER_VALUE,
                String.valueOf(currentValue));
        default -> Utils.sendMessage(this.user, this.world, Constants.ERRORS + "requirement-not-met",
                TextVariables.NUMBER, String.valueOf(s.amount()), Constants.PARAMETER_STATISTIC,
                Utils.prettifyObject(s.statistic(), this.user), Constants.PARAMETER_VALUE,
                String.valueOf(currentValue));
        }
    }

    // ---------------------------------------------------------------------
    // Section: Title parsings
    // ---------------------------------------------------------------------

    /**
     * This method pareses input message by replacing all challenge variables in [] with their values.
     * @param inputMessage inputMessage string
     * @param challenge Challenge from which these values should be taken
     * @return new String that replaces [VALUE] with correct value from challenge.
     */
    private String parseChallenge(String inputMessage, Challenge challenge) {
        String outputMessage = inputMessage;

        if (inputMessage.contains("[") && inputMessage.contains("]")) {
            outputMessage = outputMessage.replace("[friendlyName]", challenge.getFriendlyName());

            ChallengeLevel level = challenge.getLevel().isEmpty() ? null : this.manager.getLevel(challenge.getLevel());
            outputMessage = outputMessage.replace("[level]", level == null ? "" : level.getFriendlyName());

            outputMessage = outputMessage.replace("[rewardText]", challenge.getRewardText());
        }

        return ChatColor.translateAlternateColorCodes('&', outputMessage);
    }


    /**
     * This method pareses input message by replacing all level variables in [] with their values.
     * @param inputMessage inputMessage string
     * @param level level from which these values should be taken
     * @return new String that replaces [VALUE] with correct value from level.
     */
    private String parseLevel(String inputMessage, ChallengeLevel level) {
        String outputMessage = inputMessage;

        if (inputMessage.contains("[") && inputMessage.contains("]"))
        {
            outputMessage = outputMessage.replace("[friendlyName]", level.getFriendlyName());
            outputMessage = outputMessage.replace("[rewardText]", level.getRewardText());
        }

        return ChatColor.translateAlternateColorCodes('&', outputMessage);
    }

    // ---------------------------------------------------------------------
    // Section: Simple getter methods
    // ---------------------------------------------------------------------


    /**
     * This is simple cast method. Easier access to IslandRequirements.
     * @return Island Requirements
     */
    private IslandRequirements getIslandRequirements() {
        return this.challenge.getRequirements();
    }


    /**
     * This is simple cast method. Easier access to InventoryRequirements.
     * @return Inventory Requirements
     */
    private InventoryRequirements getInventoryRequirements() {
        return this.challenge.getRequirements();
    }


    /**
     * This is simple cast method. Easier access to OtherRequirements.
     * @return Other Requirements
     */
    private OtherRequirements getOtherRequirements() {
        return this.challenge.getRequirements();
    }


    // ---------------------------------------------------------------------
    // Section: Team helpers
    // ---------------------------------------------------------------------


    /**
     * @return the island the completing user belongs to in this world, or null.
     */
    private Island getIsland()
    {
        return this.addon.getIslands().getIsland(this.world, this.user);
    }


    /**
     * @return total number of members on the completing user's team (all ranks &gt;= member).
     */
    private int getTeamSize()
    {
        Island island = this.getIsland();
        return island == null ? 0 : island.getMemberSet().size();
    }


    /**
     * @return the online members of the completing user's team (including the user).
     */
    private List<Player> getOnlineTeamMembers()
    {
        Island island = this.getIsland();

        if (island == null)
        {
            return Collections.emptyList();
        }

        return island.getMemberSet().stream().
                map(Bukkit::getPlayer).
                filter(Objects::nonNull).
                toList();
    }


    /**
     * Checks the team gate for a team challenge: the user must have a team of at least 2, and the
     * required fraction of members must be online. Sends the relevant error message on failure.
     *
     * @return true if the team presence requirement is met.
     */
    private boolean hasRequiredTeamPresence()
    {
        int teamSize = this.getTeamSize();

        if (teamSize < 2)
        {
            Utils.sendMessage(this.user, this.world, Constants.ERRORS + "no-team");
            return false;
        }

        int required = TeamChallengeUtils.requiredPresentCount(teamSize, this.challenge.getTeamPresence());
        int online = this.getOnlineTeamMembers().size();

        if (online < required)
        {
            Utils.sendMessage(this.user, this.world, Constants.ERRORS + "insufficient-team",
                    Constants.PARAMETER_NUMBER, String.valueOf(required),
                    "[online]", String.valueOf(online));
            return false;
        }

        return true;
    }


    /**
     * Checks if two items match, considering the ignore-metadata setting. For potion-like materials
     * that are in the ignore-metadata set, compares the base potion type while ignoring other metadata.
     * For non-potion materials in the ignore-metadata set, uses type-only comparison. For materials
     * not in the ignore-metadata set, uses full similarity comparison, except that the anvil
     * repair cost component is ignored.
     *
     * @param candidate candidate item from inventory
     * @param required required item template
     * @param ignoreMetaData set of materials to ignore metadata for
     * @return true if the items match
     */
    private static boolean itemsMatch(ItemStack candidate, ItemStack required, Set<Material> ignoreMetaData)
    {
        if (candidate == null || required == null)
        {
            return false;
        }

        if (!candidate.getType().equals(required.getType()))
        {
            return false;
        }

        // If metadata should not be ignored, use full similarity check. The anvil repair cost is
        // disregarded so that, e.g., enchanted books combined in an anvil still match (#433).
        if (!ignoreMetaData.contains(required.getType()))
        {
            return Utils.isSimilarIgnoringRepairCost(candidate, required);
        }

        // Metadata is being ignored. For potion-like materials, still compare base potion type.
        if (Utils.isPotionLike(required.getType()))
        {
            return Utils.comparePotionType(candidate, required);
        }

        // For non-potion materials, type-only matching is sufficient
        return true;
    }

    /**
     * Counts how many of {@code required} a single player holds, honouring the challenge's
     * ignore-meta-data setting.
     *
     * @param player player to inspect
     * @param required required item template
     * @return number held
     */
    private int countInInventory(Player player, ItemStack required)
    {
        return Arrays.stream(player.getInventory().getContents()).
                filter(Objects::nonNull).
                filter(i -> itemsMatch(i, required, this.getInventoryRequirements().getIgnoreMetaData())).
                mapToInt(ItemStack::getAmount).sum();
    }


    /**
     * Removes up to {@code amount} of matching items from a single player's inventory.
     *
     * @param player player to take from
     * @param required required item template (for matching)
     * @param amount amount to remove
     * @return amount actually removed
     */
    private int removeFromInventory(Player player, ItemStack required, int amount)
    {
        if (amount <= 0)
        {
            return 0;
        }

        List<ItemStack> itemsInInventory = Arrays.stream(player.getInventory().getContents()).
                filter(Objects::nonNull).
                filter(i -> itemsMatch(i, required, this.getInventoryRequirements().getIgnoreMetaData())).
                toList();

        int toRemove = amount;

        for (ItemStack itemStack : itemsInInventory)
        {
            if (toRemove <= 0)
            {
                break;
            }

            int inStack = itemStack.getAmount();

            if (inStack >= toRemove)
            {
                itemStack.setAmount(inStack - toRemove);
                toRemove = 0;
            }
            else
            {
                itemStack.setAmount(0);
                toRemove -= inStack;
            }
        }

        return amount - toRemove;
    }


    /**
     * Reads a single player's raw value for the given statistic requirement.
     *
     * @param player the player
     * @param s statistic requirement
     * @return the statistic value
     */
    private int statisticValue(Player player, StatisticRec s)
    {
        return switch (Objects.requireNonNull(s.statistic()).getType())
        {
            case UNTYPED -> player.getStatistic(s.statistic());
            case ITEM, BLOCK -> s.material() == null ? 0 : player.getStatistic(s.statistic(), s.material());
            case ENTITY -> s.entity() == null ? 0 : player.getStatistic(s.statistic(), s.entity());
            default -> 0;
        };
    }


    /**
     * Builds the per-member baseline key for a statistic requirement.
     *
     * @param s statistic requirement
     * @param memberId member UUID
     * @return baseline key
     */
    private String statisticBaselineKey(StatisticRec s, UUID memberId)
    {
        StringBuilder key = new StringBuilder(this.challenge.getUniqueId()).
                append("|").append(Objects.requireNonNull(s.statistic()).name());

        if (s.material() != null)
        {
            key.append("-").append(s.material().name());
        }

        if (s.entity() != null)
        {
            key.append("-").append(s.entity().name());
        }

        return key.append("|").append(memberId).toString();
    }


    /**
     * Sums the increase in a statistic since the team started tracking this challenge, across all
     * online members (X3). The first time a member is seen for this challenge their current value is
     * snapshotted as the baseline, so a recruited veteran's lifetime total contributes zero.
     *
     * @param s statistic requirement
     * @return summed team delta
     */
    private int teamStatisticDelta(StatisticRec s)
    {
        int sum = 0;

        for (Player player : this.getOnlineTeamMembers())
        {
            String key = this.statisticBaselineKey(s, player.getUniqueId());
            int current = this.statisticValue(player, s);
            int baseline = this.manager.getStatisticBaseline(this.user, this.world, key);

            if (baseline < 0)
            {
                // First sighting - snapshot now so only future progress counts.
                this.manager.setStatisticBaseline(this.user, this.world, key, current);
                baseline = current;
            }

            sum += Math.max(0, current - baseline);
        }

        return sum;
    }


    // ---------------------------------------------------------------------
    // Section: Result classes
    // ---------------------------------------------------------------------


    /**
     * Contains flags on completion of challenge
     *
     * @author tastybento
     */
    static class ChallengeResult {
        /**
         * This method sets that challenge meets all requirements at least once.
         * @return Current object.
         */
        ChallengeResult setMeetsRequirements()
        {
            this.meetsRequirements = true;
            return this;
        }


        /**
         * Method sets that challenge is completed once already
         * @param completed boolean that indicate that challenge has been already completed.
         * @return Current object.
         */
        ChallengeResult setCompleted(boolean completed) {
            this.completed = completed;
            return this;
        }


        /**
         * Method sets how many times challenge can be completed.
         * @param factor Integer that represents completion count.
         * @return Current object.
         */
        ChallengeResult setCompleteFactor(int factor)
        {
            this.factor = factor;
            return this;
        }


        // ---------------------------------------------------------------------
        // Section: Requirement memory
        // ---------------------------------------------------------------------


        /**
         * Method sets requiredItems for inventory challenge.
         * @param requiredItems items that are required by inventory challenge.
         * @return Current object.
         */
        ChallengeResult setRequiredItems(List<ItemStack> requiredItems)
        {
            this.requiredItems = requiredItems;
            return this;
        }


        /**
         * Method sets queue that contains all blocks with required material type.
         * @param blocks queue that contains required materials from world.
         * @return Current object.
         */
        ChallengeResult setBlockQueue(Queue<Block> blocks)
        {
            this.blocks = blocks;
            return this;
        }

        /**
         * Method sets queue that contains all entities with required entity type.
         * @param entities queue that contains required entities from world.
         * @return Current object.
         */
        ChallengeResult setEntityQueue(Queue<Entity> entities)
        {
            this.entities = entities;
            return this;
        }


        // ---------------------------------------------------------------------
        // Section: Getters
        // ---------------------------------------------------------------------


        /**
         * Returns value of was completed variable.
         * @return value of completed variable
         */
        boolean wasCompleted()
        {
            return this.completed;
        }


        /**
         * This method returns how many times challenge can be completed.
         * @return completion count.
         */
        int getFactor() {
            return this.factor;
        }


        /**
         * This method returns if challenge requirements has been met at least once.
         * @return value of meets requirements variable.
         */
        boolean isMeetsRequirements() {
            return this.meetsRequirements;
        }


        // ---------------------------------------------------------------------
        // Section: Variables
        // ---------------------------------------------------------------------


        /**
         * Boolean that indicate that challenge has already bean completed once before.
         */
        private boolean completed;

        /**
         * Indicates that challenge can be completed.
         */
        private boolean meetsRequirements;

        /**
         * Integer that represents how many times challenge is completed
         */
        private int factor;

        /**
         * List that contains required items for Inventory Challenge
         * Necessary as it contains grouped items by type or similarity, not by limit 64.
         */
        private List<ItemStack> requiredItems;

        /**
         * Map that contains removed items and their removed count.
         */
        private Map<ItemStack, Integer> removedItems = null;

        /**
         * Queue of blocks that contains all blocks with the same type as requiredBlock from
         * challenge requirements.
         */
        private Queue<Block> blocks;

        /**
         * Queue of entities that contains all entities with the same type as requiredEntities from
         * challenge requirements.
         */
        private Queue<Entity> entities;

        /* (non-Javadoc)
         * @see java.lang.Object#toString()
         */
        @Override
        public String toString() {
            return "ChallengeResult [completed=" + completed + ", meetsRequirements=" + meetsRequirements + ", factor="
                    + factor + ", requiredItems=" + requiredItems + ", removedItems=" + removedItems + ", blocks="
                    + blocks + ", entities=" + entities + "]";
        }
    }
}
