package world.bentobox.challenges.database.object;


import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;
import org.eclipse.jdt.annotation.NonNull;

import com.google.gson.annotations.Expose;
import com.google.gson.annotations.JsonAdapter;

import world.bentobox.bentobox.BentoBox;
import world.bentobox.bentobox.database.objects.DataObject;
import world.bentobox.bentobox.database.objects.Table;
import world.bentobox.challenges.database.object.adapters.RequirementsAdapter;
import world.bentobox.challenges.database.object.adapters.TypeMigrationAdapter;
import world.bentobox.challenges.database.object.requirements.Requirements;


/**
 * Data object for challenges
 * @author tastybento
 *
 */
@Table(name = "Challenge")
public class Challenge implements DataObject
{
    /**
     * Empty constructor
     */
    public Challenge()
    {
        // Required by the database loader.
    }


    /**
     * This enum holds all Challenge Types.
     */
    public enum ChallengeType
    {
        /**
         * The player must have the items on them.
         */
        INVENTORY_TYPE,

        /**
         * Items or required entities have to be within x blocks of the player.
         */
        ISLAND_TYPE,

        /**
         * Other type, like required money / experience or island level. This my request
         * other plugins to be setup before it could work.
         */
        OTHER_TYPE,

        /**
         * Challenge based on player statistic data.
         */
        STATISTIC_TYPE
    }


    // ---------------------------------------------------------------------
    // Section: Variables
    // ---------------------------------------------------------------------

    /**
     * Unique name for challenge object.
     */
    @Expose
    private String uniqueId = "";

    /**
     * The name of the challenge. May include color codes. Single line.
     */
    @Expose
    private String friendlyName = "";

    /**
     * Whether this challenge is deployed or not.
     */
    @Expose
    private boolean deployed;

    /**
     * Description of the challenge. Will become the lore on the icon. Can include & color codes. String List.
     */
    @Expose
    private List<String> description = new ArrayList<>();

    /**
     * The icon in the GUI for this challenge. ItemStack.
     */
    @Expose
    private ItemStack icon = new ItemStack(Material.PAPER);

    /**
     * Order of this challenge. It allows define order for challenges in
     * single level. If order for challenges are equal, it will order by
     * challenge unique id.
     */
    @Expose
    private int order = -1;

    /**
     * Challenge type can be INVENTORY, OTHER or ISLAND.
     */
    @Expose
    @JsonAdapter(TypeMigrationAdapter.class)
    private ChallengeType challengeType = ChallengeType.INVENTORY_TYPE;

    /**
     * List of environments where this challenge will occur: NETHER, NORMAL, THE_END. Leave blank for all.
     */
    @Expose
    private Set<World.Environment> environment = new HashSet<>();

    /**
     * If true, the challenge will disappear from the GUI when completed
     */
    @Expose
    private boolean removeWhenCompleted;

    /**
     * Unique level ID. Empty means that challenge is in free challenge list.
     */
    @Expose
    private String level = "";

    // ---------------------------------------------------------------------
    // Section: Team related
    // ---------------------------------------------------------------------

    /**
     * If true, this is a team challenge: it is only available to islands that have
     * a team, its completion / cooldown are shared by the whole team (island-keyed),
     * and any team-aware behaviour below applies.
     */
    @Expose
    private boolean teamChallenge = false;

    /**
     * Fraction (0.0 - 1.0) of the team that must be online to complete this challenge.
     * The required present count is {@code max(2, ceil(teamSize * teamPresence))}.
     * A value of 0.0 disables the presence gate (aggregation only).
     */
    @Expose
    private double teamPresence = 0.0;

    /**
     * If true, inventory items / statistics are summed across the online team members
     * rather than checked against the single completing player.
     */
    @Expose
    private boolean aggregateTeam = false;

    /**
     * If true, every online team member must individually satisfy the requirement
     * (the "everyone pays" mechanic). For inventory costs the configured amount is the
     * team total and each present member pays {@code ceil(amount / requiredPresentCount)}.
     */
    @Expose
    private boolean perMember = false;

    /**
     * Controls visibility to players without a team. Default {@code false}: the challenge
     * is shown greyed / disabled to soloists (a recruitment nudge). If {@code true} it is
     * hidden entirely until the player has a team.
     */
    @Expose
    private boolean hideIfNoTeam = false;

    // ---------------------------------------------------------------------
    // Section: Requirement related
    // ---------------------------------------------------------------------

    /**
     * Requirements for current challenge.
     */
    @Expose
    @JsonAdapter(RequirementsAdapter.class)
    private Requirements requirements;


    // ---------------------------------------------------------------------
    // Section: Rewards
    // ---------------------------------------------------------------------

    /**
     * If this is blank, the reward text will be auto-generated, otherwise this will be used.
     */
    @Expose
    private String rewardText = "";

    /**
     * List of items the player will receive first time. ItemStack List.
     */
    @Expose
    private List<ItemStack> rewardItems = new ArrayList<>();

    /**
     * Hide the list of reward items in the GUI
     */
    @Expose
    private Boolean hideRewardItems;

    /**
     * Experience point reward
     */
    @Expose
    private int rewardExperience = 0;

    /**
     * Money reward. Economy plugin or addon required for this option.
     */
    @Expose
    private double rewardMoney = 0;

    /**
     * Island level reward. Level addon required for this option.
     */
    @Expose
    private long rewardIslandLevel = 0;

    /**
     * Commands to run when the player completes the challenge for the first time. String List
     */
    @Expose
    private List<String> rewardCommands = new ArrayList<>();

    /**
     * Percentage chance (0-100) that material rewards are given on completion.
     * Items, money, and experience are gated by a single roll.
     * Default 100 so existing challenges are unchanged.
     * Reward commands are never gated.
     */
    @Expose
    private int rewardChance = 100;

    /**
     * Set of item stacks that should ignore metadata.
     */
    @Expose
    private Set<Material> ignoreRewardMetaData = new HashSet<>();

    // ---------------------------------------------------------------------
    // Section: Repeat Rewards
    // ---------------------------------------------------------------------

    /**
     * True if the challenge is repeatable
     */
    @Expose
    private boolean repeatable;

    /**
     * Timeout for repeatable challenge before it can be completed again.
     */
    @Expose
    private long timeout;

    /**
     * Description of the repeat rewards. If blank, it will be autogenerated
     */
    @Expose
    private String repeatRewardText = "";

    /**
     * Maximum number of times the challenge can be repeated. 0 or less will mean infinite times.
     */
    @Expose
    private int maxTimes = 0;

    /**
     * Repeat experience reward
     */
    @Expose
    private int repeatExperienceReward = 0;

    /**
     * Reward items for repeating the challenge. List of ItemStacks.
     */
    @Expose
    private List<ItemStack> repeatItemReward = new ArrayList<>();

    /**
     * Repeat money reward. Economy plugin or addon required for this option.
     */
    @Expose
    private double repeatMoneyReward;

    /**
     * Repeat island level reward. Level addon required for this option.
     */
    @Expose
    private long repeatIslandLevel = 0;

    /**
     * Commands to run when challenge is repeated. String List.
     */
    @Expose
    private List<String> repeatRewardCommands = new ArrayList<>();


    // ---------------------------------------------------------------------
    // Section: Getters
    // ---------------------------------------------------------------------


    /**
     * @return the uniqueId
     */
    @Override
    public String getUniqueId()
    {
        return uniqueId;
    }


    /**
     * @return the friendlyName
     */
    public String getFriendlyName()
    {
        return friendlyName.isEmpty() ? uniqueId : friendlyName;
    }


    /**
     * @return the deployed
     */
    public boolean isDeployed()
    {
        return deployed;
    }


    /**
     * @return the description
     */
    public List<String> getDescription()
    {
        return description;
    }


    /**
     * @return the icon
     */
    public ItemStack getIcon()
    {
        return icon !=null ? icon.clone() : new ItemStack(Material.PAPER);
    }


    /**
     * @return the order
     */
    public int getOrder()
    {
        return order;
    }


    /**
     * @return the challengeType
     */
    public ChallengeType getChallengeType()
    {
        return challengeType;
    }


    /**
     * @return the environment
     */
    public Set<World.Environment> getEnvironment()
    {
        return environment;
    }


    /**
     * @return the level
     */
    public String getLevel()
    {
        return level;
    }


    /**
     * @return the removeWhenCompleted
     */
    public boolean isRemoveWhenCompleted()
    {
        return removeWhenCompleted;
    }


    /**
     * @return whether this is a team challenge
     */
    public boolean isTeamChallenge()
    {
        return teamChallenge;
    }


    /**
     * @return the fraction (0.0 - 1.0) of the team that must be online
     */
    public double getTeamPresence()
    {
        return teamPresence;
    }


    /**
     * @return whether inventory / statistics are aggregated across online members
     */
    public boolean isAggregateTeam()
    {
        return aggregateTeam;
    }


    /**
     * @return whether every online member must individually satisfy the requirement
     */
    public boolean isPerMember()
    {
        return perMember;
    }


    /**
     * @return whether the challenge is hidden entirely from players without a team
     */
    public boolean isHideIfNoTeam()
    {
        return hideIfNoTeam;
    }


    /**
     * Method Challenge#getRequirements returns the requirements of this object.
     * @return the requirements (type Requirements) of this object.
     */
    @SuppressWarnings("unchecked")
    public <T extends Requirements> T getRequirements()
    {
        return (T) this.requirements;
    }


    /**
     * @return the rewardText
     */
    public String getRewardText()
    {
        return rewardText;
    }


    /**
     * @return the rewardItems
     */
    public List<ItemStack> getRewardItems()
    {
        return rewardItems;
    }


    /**
     * @return the rewardExperience
     */
    public int getRewardExperience()
    {
        return rewardExperience;
    }


    /**
     * @return the rewardMoney
     */
    public double getRewardMoney()
    {
        return rewardMoney;
    }


    /**
     * @return the rewardIslandLevel
     */
    public long getRewardIslandLevel()
    {
        return rewardIslandLevel;
    }


    /**
     * @return the rewardCommands
     */
    public List<String> getRewardCommands()
    {
        return rewardCommands;
    }


    /**
     * Gets the reward chance percentage (0-100).
     * @return the rewardChance
     */
    public int getRewardChance()
    {
        return rewardChance;
    }


    /**
     * @return the repeatable
     */
    public boolean isRepeatable()
    {
        return repeatable;
    }


    /**
     * @return the repeatRewardText
     */
    public String getRepeatRewardText()
    {
        return repeatRewardText;
    }


    /**
     * @return the maxTimes
     */
    public int getMaxTimes()
    {
        return maxTimes;
    }


    /**
     * @return the repeatExperienceReward
     */
    public int getRepeatExperienceReward()
    {
        return repeatExperienceReward;
    }


    /**
     * @return the repeatItemReward
     */
    public List<ItemStack> getRepeatItemReward()
    {
        return repeatItemReward;
    }


    /**
     * @return the repeatMoneyReward
     */
    public double getRepeatMoneyReward()
    {
        return repeatMoneyReward;
    }


    /**
     * @return the repeatIslandLevel
     */
    public long getRepeatIslandLevel()
    {
        return repeatIslandLevel;
    }


    /**
     * @return the repeatRewardCommands
     */
    public List<String> getRepeatRewardCommands()
    {
        return repeatRewardCommands;
    }


    /**
     * Gets timeout.
     *
     * @return the timeout
     */
    public long getTimeout()
    {
        return timeout;
    }


    /**
     * Gets ignore reward meta data.
     *
     * @return the ignore reward meta data
     */
    public Set<Material> getIgnoreRewardMetaData()
    {
        return ignoreRewardMetaData;
    }


    // ---------------------------------------------------------------------
    // Section: Setters
    // ---------------------------------------------------------------------


    /**
     * @param uniqueId the uniqueId to set
     */
    @Override
    public void setUniqueId(String uniqueId)
    {
        this.uniqueId = uniqueId;
    }


    /**
     * This method sets the friendlyName value.
     * @param friendlyName the friendlyName new value.
     *
     */
    public void setFriendlyName(String friendlyName)
    {
        this.friendlyName = friendlyName;
    }


    /**
     * This method sets the deployed value.
     * @param deployed the deployed new value.
     *
     */
    public void setDeployed(boolean deployed)
    {
        this.deployed = deployed;
    }


    /**
     * This method sets the description value.
     * @param description the description new value.
     *
     */
    public void setDescription(List<String> description)
    {
        this.description = description;
    }


    /**
     * This method sets the icon value.
     * @param icon the icon new value.
     *
     */
    public void setIcon(ItemStack icon)
    {
        this.icon = icon;
    }


    /**
     * This method sets the order value.
     * @param order the order new value.
     *
     */
    public void setOrder(int order)
    {
        this.order = order;
    }


    /**
     * This method sets the challengeType value.
     * @param challengeType the challengeType new value.
     *
     */
    public void setChallengeType(ChallengeType challengeType)
    {
        this.challengeType = challengeType;
    }


    /**
     * This method sets the environment value.
     * @param environment the environment new value.
     *
     */
    public void setEnvironment(Set<World.Environment> environment)
    {
        this.environment = environment;
    }


    /**
     * This method sets the level value.
     * @param level the level new value.
     */
    public void setLevel(@NonNull String level)
    {
        this.level = level;
    }


    /**
     * This method sets the removeWhenCompleted value.
     * @param removeWhenCompleted the removeWhenCompleted new value.
     *
     */
    public void setRemoveWhenCompleted(boolean removeWhenCompleted)
    {
        this.removeWhenCompleted = removeWhenCompleted;
    }


    /**
     * @param teamChallenge the teamChallenge new value.
     */
    public void setTeamChallenge(boolean teamChallenge)
    {
        this.teamChallenge = teamChallenge;
    }


    /**
     * @param teamPresence the teamPresence new value (0.0 - 1.0).
     */
    public void setTeamPresence(double teamPresence)
    {
        this.teamPresence = teamPresence;
    }


    /**
     * @param aggregateTeam the aggregateTeam new value.
     */
    public void setAggregateTeam(boolean aggregateTeam)
    {
        this.aggregateTeam = aggregateTeam;
    }


    /**
     * @param perMember the perMember new value.
     */
    public void setPerMember(boolean perMember)
    {
        this.perMember = perMember;
    }


    /**
     * @param hideIfNoTeam the hideIfNoTeam new value.
     */
    public void setHideIfNoTeam(boolean hideIfNoTeam)
    {
        this.hideIfNoTeam = hideIfNoTeam;
    }


    /**
     * This method sets the rewardText value.
     * @param rewardText the rewardText new value.
     *
     */
    public void setRewardText(String rewardText)
    {
        this.rewardText = rewardText;
    }


    /**
     * This method sets the rewardItems value.
     * @param rewardItems the rewardItems new value.
     *
     */
    public void setRewardItems(List<ItemStack> rewardItems)
    {
        this.rewardItems = rewardItems;
    }


    /**
     * This method sets the rewardExperience value.
     * @param rewardExperience the rewardExperience new value.
     *
     */
    public void setRewardExperience(int rewardExperience)
    {
        this.rewardExperience = rewardExperience;
    }


    /**
     * This method sets the rewardMoney value.
     * @param rewardMoney the rewardMoney new value.
     *
     */
    public void setRewardMoney(double rewardMoney)
    {
        this.rewardMoney = rewardMoney;
    }


    /**
     * This method sets the rewardIslandLevel value.
     * @param rewardIslandLevel the rewardIslandLevel new value.
     *
     */
    public void setRewardIslandLevel(long rewardIslandLevel)
    {
        this.rewardIslandLevel = rewardIslandLevel;
    }


    /**
     * This method sets the rewardCommands value.
     * @param rewardCommands the rewardCommands new value.
     *
     */
    public void setRewardCommands(List<String> rewardCommands)
    {
        this.rewardCommands = rewardCommands;
    }


    /**
     * Sets the reward chance percentage. Values are clamped to 1-100: 0 would mean rewards
     * are never given, which is not allowed.
     * @param rewardChance the rewardChance new value (1-100).
     */
    public void setRewardChance(int rewardChance)
    {
        this.rewardChance = Math.clamp(rewardChance, 1, 100);
    }


    /**
     * This method sets the repeatable value.
     * @param repeatable the repeatable new value.
     *
     */
    public void setRepeatable(boolean repeatable)
    {
        this.repeatable = repeatable;
    }


    /**
     * This method sets the repeatRewardText value.
     * @param repeatRewardText the repeatRewardText new value.
     *
     */
    public void setRepeatRewardText(String repeatRewardText)
    {
        this.repeatRewardText = repeatRewardText;
    }


    /**
     * This method sets the maxTimes value.
     * @param maxTimes the maxTimes new value.
     *
     */
    public void setMaxTimes(int maxTimes)
    {
        this.maxTimes = maxTimes;
    }


    /**
     * This method sets the repeatExperienceReward value.
     * @param repeatExperienceReward the repeatExperienceReward new value.
     *
     */
    public void setRepeatExperienceReward(int repeatExperienceReward)
    {
        this.repeatExperienceReward = repeatExperienceReward;
    }


    /**
     * This method sets the repeatItemReward value.
     * @param repeatItemReward the repeatItemReward new value.
     *
     */
    public void setRepeatItemReward(List<ItemStack> repeatItemReward)
    {
        this.repeatItemReward = repeatItemReward;
    }


    /**
     * This method sets the repeatMoneyReward value.
     * @param repeatMoneyReward the repeatMoneyReward new value.
     *
     */
    public void setRepeatMoneyReward(double repeatMoneyReward)
    {
        this.repeatMoneyReward = repeatMoneyReward;
    }


    /**
     * This method sets the repeatIslandLevel value.
     * @param repeatIslandLevel the repeatIslandLevel new value.
     *
     */
    public void setRepeatIslandLevel(long repeatIslandLevel)
    {
        this.repeatIslandLevel = repeatIslandLevel;
    }


    /**
     * This method sets the repeatRewardCommands value.
     * @param repeatRewardCommands the repeatRewardCommands new value.
     *
     */
    public void setRepeatRewardCommands(List<String> repeatRewardCommands)
    {
        this.repeatRewardCommands = repeatRewardCommands;
    }


    /**
     * Method Challenge#setRequirements sets new value for the requirements of this object.
     * @param requirements new value for this object.
     *
     */
    public void setRequirements(Requirements requirements)
    {
        this.requirements = requirements;
    }


    /**
     * Sets timeout.
     *
     * @param timeout the timeout
     */
    public void setTimeout(long timeout)
    {
        this.timeout = timeout;
    }


    /**
     * Sets ignore reward meta data.
     *
     * @param ignoreRewardMetaData the ignore reward meta data
     */
    public void setIgnoreRewardMetaData(Set<Material> ignoreRewardMetaData)
    {
        this.ignoreRewardMetaData = ignoreRewardMetaData;
    }


    // ---------------------------------------------------------------------
    // Section: Other methods
    // ---------------------------------------------------------------------


    /**
     * This method match if given gameMode relates to current challenge. It is detected
     * via challenge uniqueId, as it always must start with gameMode name.
     * This method is created to avoid issues with capital letters in world names in 1.14
     * and readjust to store GameMode name instead of world name.
     * @param gameMode Name that must be checked.
     * @return {@code true} if current challenge relates to given gameMode name, otherwise
     * {@code false}.
     */
    public boolean matchGameMode(String gameMode)
    {
        return gameMode != null &&
            this.uniqueId.regionMatches(true, 0, gameMode, 0, gameMode.length());
    }


    /**
     * @see java.lang.Object#hashCode()
     * @return int
     */
    @Override
    public int hashCode()
    {
        final int prime = 31;
        int result = 1;
        result = prime * result + ((uniqueId == null) ? 0 : uniqueId.hashCode());
        return result;
    }


    /**
     * @see java.lang.Object#equals(Object) ()
     * @param obj of type Object
     * @return boolean
     */
    @Override
    public boolean equals(Object obj)
    {
        if (this == obj)
        {
            return true;
        }

        if (!(obj instanceof Challenge other))
        {
            return false;
        }

        if (uniqueId == null)
        {
            return other.uniqueId == null;
        }
        else
        {
            return uniqueId.equalsIgnoreCase(other.uniqueId);
        }
    }


    /**
     * This method checks if variable values are valid for current level.
     * @return {@code true} if all object values are valid, {@code false} otherwise.
     */
    public boolean isValid()
    {
        return this.uniqueId != null &&
            !this.uniqueId.isEmpty() &&
            this.friendlyName != null &&
            this.description != null &&
            this.icon != null &&
            this.challengeType != null &&
            this.environment != null &&
            this.level != null &&

            this.requirements.isValid() &&

            this.rewardText != null &&
            this.rewardItems.stream().noneMatch(Objects::isNull) &&
            this.rewardCommands != null &&

            this.repeatRewardText != null &&
            this.repeatItemReward.stream().noneMatch(Objects::isNull) &&
            this.repeatRewardCommands != null;
    }

    /**
     * Returns a deep copy of this challenge.
     * @return a new Challenge copied from this object.
     */
    public Challenge copy()
    {
        Challenge clone;

        try
        {
            clone = new Challenge();
            // Copy primitive and String fields
            clone.setUniqueId(this.uniqueId);
            clone.setFriendlyName(this.friendlyName);
            clone.setDeployed(this.deployed);
            clone.setOrder(this.order);
            clone.setLevel(this.level);

            // Clone collections (Strings are immutable so shallow copy is fine)
            clone.setDescription(new ArrayList<>(this.description));
            clone.setEnvironment(new HashSet<>(this.environment));
            clone.setRewardCommands(new ArrayList<>(this.rewardCommands));
            clone.setIgnoreRewardMetaData(new HashSet<>(this.ignoreRewardMetaData));

            // Clone mutable objects (ItemStacks, etc.)
            clone.setIcon(this.icon.clone());
            clone.setRewardItems(this.rewardItems.stream().map(ItemStack::clone)
                    .collect(Collectors.toCollection(() -> new ArrayList<>(this.rewardItems.size()))));
            clone.setRepeatItemReward(this.repeatItemReward.stream().map(ItemStack::clone)
                    .collect(Collectors.toCollection(() -> new ArrayList<>(this.repeatItemReward.size()))));
            clone.setRepeatRewardCommands(new ArrayList<>(this.repeatRewardCommands));

            // Clone enum field
            clone.setChallengeType(ChallengeType.valueOf(this.challengeType.name()));

            // Clone boolean and numeric fields
            clone.setRemoveWhenCompleted(this.removeWhenCompleted);
            clone.setTeamChallenge(this.teamChallenge);
            clone.setTeamPresence(this.teamPresence);
            clone.setAggregateTeam(this.aggregateTeam);
            clone.setPerMember(this.perMember);
            clone.setHideIfNoTeam(this.hideIfNoTeam);
            clone.setRewardExperience(this.rewardExperience);
            clone.setRewardMoney(this.rewardMoney);
            clone.setRewardChance(this.rewardChance);
            clone.setRewardIslandLevel(this.rewardIslandLevel);
            clone.setRepeatable(this.repeatable);
            clone.setTimeout(this.timeout);
            clone.setRepeatRewardText(this.repeatRewardText);
            clone.setMaxTimes(this.maxTimes);
            clone.setRepeatExperienceReward(this.repeatExperienceReward);
            clone.setRepeatMoneyReward(this.repeatMoneyReward);
            clone.setRepeatIslandLevel(this.repeatIslandLevel);

            // Copy custom objects
            clone.setRequirements(this.requirements.copy());

            // Clone the remaining String field
            clone.setRewardText(this.rewardText);

            // Clone the Boolean field
            clone.setHideRewardItems(this.hideRewardItems);
        }
        catch (Exception e)
        {
            BentoBox.getInstance().logError("Failed to clone Challenge " + this.uniqueId);
            BentoBox.getInstance().logStacktrace(e);
            clone = this;
            this.deployed = false;
        }

        return clone;
    }

    /**
     * @return the hideRewardItems
     */
    public boolean isHideRewardItems() {
        return Objects.requireNonNullElse(hideRewardItems, false);
    }

    /**
     * @param hideRewardItems the hideRewardItems to set
     */
    public void setHideRewardItems(Boolean hideRewardItems) {
        this.hideRewardItems = hideRewardItems;
    }
}