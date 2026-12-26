//
// Created by BONNe
// Copyright - 2021
//

package world.bentobox.challenges.panel;

import java.time.Duration;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;
import org.eclipse.jdt.annotation.NonNull;
import org.eclipse.jdt.annotation.Nullable;

import world.bentobox.bentobox.api.panels.PanelItem;
import world.bentobox.bentobox.api.panels.builders.PanelItemBuilder;
import world.bentobox.bentobox.api.user.User;
import world.bentobox.bentobox.database.objects.Island;
import world.bentobox.bentobox.util.Util;
import world.bentobox.challenges.ChallengesAddon;
import world.bentobox.challenges.database.object.Challenge;
import world.bentobox.challenges.database.object.ChallengeLevel;
import world.bentobox.challenges.database.object.requirements.InventoryRequirements;
import world.bentobox.challenges.database.object.requirements.IslandRequirements;
import world.bentobox.challenges.database.object.requirements.OtherRequirements;
import world.bentobox.challenges.database.object.requirements.StatisticRequirements;
import world.bentobox.challenges.database.object.requirements.StatisticRequirements.StatisticRec;
import world.bentobox.challenges.managers.ChallengesManager;
import world.bentobox.challenges.utils.Constants;
import world.bentobox.challenges.utils.LevelStatus;
import world.bentobox.challenges.utils.TeamChallengeUtils;
import world.bentobox.challenges.utils.Utils;

/**
 * This class contains common methods for all panels.
 */
public abstract class CommonPanel {
    private static final long MAXSIZE = 10;

    /**
     * This is default constructor for all classes that extends CommonPanel.
     *
     * @param addon ChallengesAddon instance.
     * @param user  User who opens panel.
     */
    protected CommonPanel(ChallengesAddon addon, User user, World world, String topLabel, String permissionPrefix) {
        this.addon = addon;
        this.world = world;
        this.manager = addon.getChallengesManager();
        this.user = user;

        this.topLabel = topLabel;
        this.permissionPrefix = permissionPrefix;

        this.parentPanel = null;

        this.returnButton = new PanelItemBuilder().name(this.user.getTranslation(Constants.BUTTON + "quit.name"))
                .description(this.user.getTranslationOrNothing(Constants.BUTTON + "quit.description")).description("")
                .description(this.user.getTranslationOrNothing(Constants.TIPS + "click-to-quit"))
                .icon(Material.OAK_DOOR).clickHandler((panel, user1, clickType, i) -> {
                    this.user.closeInventory();
                    return true;
                }).build();
    }

    /**
     * This is default constructor for all classes that extends CommonPanel.
     *
     * @param parentPanel Parent panel of current panel.
     */
    protected CommonPanel(@NonNull CommonPanel parentPanel) {
        this.addon = parentPanel.addon;
        this.manager = parentPanel.manager;
        this.user = parentPanel.user;
        this.world = parentPanel.world;

        this.topLabel = parentPanel.topLabel;
        this.permissionPrefix = parentPanel.permissionPrefix;

        this.parentPanel = parentPanel;

        this.returnButton = new PanelItemBuilder().name(this.user.getTranslation(Constants.BUTTON + "return.name"))
                .description(this.user.getTranslationOrNothing(Constants.BUTTON + "return.description")).description("")
                .description(this.user.getTranslationOrNothing(Constants.TIPS + "click-to-return"))
                .icon(Material.OAK_DOOR).clickHandler((panel, user1, clickType, i) -> {
                    this.parentPanel.build();
                    return true;
                }).build();
    }

    /**
     * This method allows building panel.
     */
    protected abstract void build();

    /**
     * This method reopens given panel.
     * 
     * @param panel Panel that must be reopened.
     */
    public static void reopen(CommonPanel panel) {
        panel.build();
    }

    // ---------------------------------------------------------------------
    // Section: Click handlers
    // ---------------------------------------------------------------------

    /**
     * Creates a click handler that performs the change and rebuilds the panel.
     *
     * @param change Change that must be performed.
     * @return click handler.
     */
    protected PanelItem.ClickHandler changeAndRebuild(Runnable change)
    {
        return (panel, clicker, clickType, slot) -> {
            change.run();
            this.build();
            return true;
        };
    }


    /**
     * Creates a click handler that asks for a number. The panel is rebuilt afterwards.
     *
     * @param setter Consumer of the number. It is not called if the input is canceled.
     * @param question Translation key of the question.
     * @param min Minimal value.
     * @param max Maximal value.
     * @return click handler.
     */
    protected PanelItem.ClickHandler numberInput(Consumer<Number> setter, String question, Number min, Number max)
    {
        return (panel, clicker, clickType, slot) -> {
            Consumer<Number> numberConsumer = number -> {
                if (number != null)
                {
                    setter.accept(number);
                }

                // reopen panel
                this.build();
            };

            ConversationUtils.createNumericInput(numberConsumer, this.user,
                this.user.getTranslation(question), min, max);

            return true;
        };
    }


    /**
     * Creates a click handler that asks for lines of text, or clears them on shift click. The panel
     * is rebuilt afterwards.
     *
     * @param current Supplier of the current lines.
     * @param setter Consumer of the new lines. It is not called if the input is canceled.
     * @param question Translation key of the question.
     * @param success Translation key of the success message.
     * @return click handler.
     */
    protected PanelItem.ClickHandler listInput(Supplier<List<String>> current,
        Consumer<List<String>> setter,
        String question,
        String success)
    {
        return (panel, clicker, clickType, slot) -> {
            Consumer<List<String>> consumer = value -> {
                if (value != null)
                {
                    setter.accept(value);
                }

                this.build();
            };

            if (!current.get().isEmpty() && clickType.isShiftClick())
            {
                // Reset to the empty value
                consumer.accept(Collections.emptyList());
            }
            else
            {
                // start conversation
                ConversationUtils.createStringListInput(consumer, clicker,
                    clicker.getTranslation(question),
                    clicker.getTranslation(success),
                    current.get());
            }

            return true;
        };
    }


    /**
     * Fills a button that switches a boolean value.
     *
     * @param builder Builder of the button.
     * @param description Description of the button.
     * @param reference Translation reference of the button.
     * @param icon Icon of the button.
     * @param getter Getter of the value.
     * @param setter Setter of the value.
     */
    protected void fillToggle(PanelItemBuilder builder,
        List<String> description,
        String reference,
        Material icon,
        BooleanSupplier getter,
        Consumer<Boolean> setter)
    {
        description.add(this.user.getTranslation(reference +
            (getter.getAsBoolean() ? Constants.ENABLED_KEY : Constants.DISABLED_KEY)));
        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_TOGGLE));

        builder.icon(new ItemStack(icon));
        builder.glow(getter.getAsBoolean());
        builder.clickHandler(this.changeAndRebuild(() -> setter.accept(!getter.getAsBoolean())));
    }


    // ---------------------------------------------------------------------
    // Section: Common methods
    // ---------------------------------------------------------------------

    /**
     * This method generates and returns given challenge description. It is used
     * here to avoid multiple duplicates, as it would be nice to have single place
     * where challenge could be generated.
     * 
     * @param challenge Challenge which description must be generated.
     * @param target    target player.
     * @return List of strings that will be used in challenges description.
     */
    protected List<String> generateChallengeDescription(Challenge challenge, @Nullable User target) {
        // Determine if the challenge has been completed at least once
        boolean isCompletedOnce = target != null
                && this.manager.isChallengeComplete(target.getUniqueId(), this.world, challenge);

        // Calculate how many times the challenge has been completed
        long doneTimes = this.getDoneTimes(challenge, target, isCompletedOnce);

        // Determine if the challenge has been fully completed (non-repeatable or reached max times)
        boolean isCompletedAll = isCompletedOnce
                && (!challenge.isRepeatable() || (challenge.getMaxTimes() > 0 && doneTimes >= challenge.getMaxTimes()));

        final String description = this.getChallengeText(challenge);

        // Generate dynamic sections of the challenge lore
        String status = this.generateChallengeStatus(isCompletedOnce, isCompletedAll, doneTimes,
                challenge.getMaxTimes());
        String requirements = isCompletedAll ? "" : this.generateRequirements(challenge, target);
        String rewards = isCompletedAll ? "" : this.generateRewards(challenge, isCompletedOnce);
        String coolDown = (isCompletedAll || challenge.getTimeout() <= 0) ? ""
                : this.generateCoolDown(challenge, target);

        List<String> result = this.generateLore(description, requirements, rewards, status, coolDown);

        // Append the team requirement line for team challenges, unless it is fully completed
        // (non-repeatable and done, or repeatable and maxed out) - then the requirement is moot.
        if (challenge.isTeamChallenge() && !isCompletedAll)
        {
            String teamLine = this.generateTeamRequirement(challenge, target);

            if (!teamLine.isEmpty())
            {
                result.add(teamLine);
            }
        }

        return result;
    }


    /**
     * Joins the sections of the challenge lore and splits them into lines.
     *
     * @param description description text
     * @param requirements requirements text
     * @param rewards rewards text
     * @param status status text
     * @param coolDown cool down text
     * @return modifiable list of lines
     */
    private List<String> generateLore(String description, String requirements, String rewards, String status,
            String coolDown)
    {
        // Build a reference key for translation lookups
        final String referenceKey = Constants.DESCRIPTIONS + "challenge.";

        String returnString;
        // Check if the description (after removing blank lines) is not empty
        if (!description.replaceAll(Constants.BLANK_LINE_REGEX, "").isEmpty()) {
            // Retrieve the lore translation without the description placeholder
            returnString = this.user.getTranslationOrNothing(referenceKey + "lore", "[requirements]", requirements,
                    Constants.PARAMETER_REWARDS, rewards, Constants.PARAMETER_STATUS, status, "[cooldown]", coolDown);

            // Remove any empty lines from the translated text and split it into individual lines
            return Arrays.stream(returnString.replaceAll(Constants.BLANK_LINE_REGEX, "").split("\n"))
                    .map(line -> line.contains(Constants.PARAMETER_DESCRIPTION)
                            ? line.replace(Constants.PARAMETER_DESCRIPTION, description)
                            : line)
                    .collect(Collectors.toList());
        } else {
            // If description is empty, pass it directly as a parameter to the translation
            returnString = this.user.getTranslationOrNothing(referenceKey + "lore", Constants.PARAMETER_DESCRIPTION,
                    description, "[requirements]", requirements, Constants.PARAMETER_REWARDS, rewards, Constants.PARAMETER_STATUS, status, "[cooldown]",
                    coolDown);

            // Remove empty lines and return the resulting lines as a list
            return Arrays.stream(returnString.replaceAll(Constants.BLANK_LINE_REGEX, "").split("\n"))
                    .collect(Collectors.toList());
        }
    }


    /**
     * Returns how many times the challenge is shown as done.
     *
     * @param challenge the challenge
     * @param target the viewing user (may be null for admin views)
     * @param isCompletedOnce true if the challenge has been completed at least once
     * @return completion count
     */
    private long getDoneTimes(Challenge challenge, @Nullable User target, boolean isCompletedOnce)
    {
        if (target != null && challenge.isRepeatable())
        {
            return this.manager.getChallengeTimes(target, this.world, challenge);
        }

        return isCompletedOnce ? 0 : 1;
    }


    /**
     * Returns the description text of the challenge. A custom translation is more important than the
     * description that is stored in the challenge.
     *
     * @param challenge the challenge
     * @return description text
     */
    private String getChallengeText(Challenge challenge)
    {
        String description = this.user
                .getTranslationOrNothing(Constants.CHALLENGES_CHALLENGES + challenge.getUniqueId() + ".description");

        if (description.isEmpty()) {
            // Combine the challenge description list into a single string, apply the configured
            // default colour to each line, and translate color codes.
            description = Util.translateColorCodes(Utils.applyDefaultColor(
                    String.join("\n", challenge.getDescription()),
                    this.addon.getChallengesSettings().getDescriptionColor()));
        }

        // Replace any [label] placeholder with the actual top label
        return description.replace("[label]", this.topLabel);
    }


    /**
     * Builds the "Team: x/y online" lore line for a team challenge. If the viewing target has a
     * team, the current online / required counts are shown; otherwise only the required fraction.
     *
     * @param challenge the team challenge
     * @param target the viewing user (may be null for admin views)
     * @return a single lore line, or empty string if nothing to show
     */
    protected String generateTeamRequirement(Challenge challenge, @Nullable User target)
    {
        int teamSize = 0;
        int online = 0;

        if (target != null && this.addon.getIslands() != null)
        {
            Island island = this.addon.getIslands().getIsland(this.world, target);

            if (island != null)
            {
                teamSize = island.getMemberSet().size();
                online = (int) island.getMemberSet().stream().
                        map(org.bukkit.Bukkit::getPlayer).
                        filter(java.util.Objects::nonNull).
                        count();
            }
        }

        // The viewer has no team: this challenge cannot be completed by them.
        if (target != null && teamSize < 2)
        {
            return this.user.getTranslationOrNothing(Constants.DESCRIPTIONS + "challenge.team-required");
        }

        int required = TeamChallengeUtils.requiredPresentCount(Math.max(teamSize, 2), challenge.getTeamPresence());

        // Presence gate disabled (e.g. Combined Effort): nothing to show.
        if (required <= 0)
        {
            return "";
        }

        return this.user.getTranslationOrNothing(Constants.DESCRIPTIONS + "challenge.team-requirement",
                "[online]", String.valueOf(online),
                Constants.PARAMETER_NUMBER, String.valueOf(required),
                "[size]", String.valueOf(teamSize));
    }


    /**
     * Generate cool down string.
     *
     * @param challenge the challenge
     * @param target    the target
     * @return the string
     */
    private String generateCoolDown(Challenge challenge, @Nullable User target) {
        final String reference = Constants.DESCRIPTIONS + "challenge.cooldown.";

        String coolDown;

        if (target != null && this.manager.isBreachingTimeOut(target, this.world, challenge)) {
            long missing = this.manager.getLastCompletionDate(this.user, this.world, challenge) + challenge.getTimeout()
                    - System.currentTimeMillis();

            coolDown = this.user.getTranslation(reference + "wait-time", "[time]",
                    Utils.parseDuration(Duration.ofMillis(missing), this.user));
        } else {
            coolDown = "";
        }

        String timeout = this.user.getTranslation(reference + "timeout", "[time]",
                Utils.parseDuration(Duration.ofMillis(challenge.getTimeout()), this.user));

        return this.user.getTranslation(reference + "lore", "[timeout]", timeout, "[wait-time]", coolDown);
    }

    /**
     * This method generate requirements description for given challenge.
     * 
     * @param challenge Challenge which requirements must be generated.
     * @return Lore message with requirements.
     */
    private String generateRequirements(Challenge challenge, @Nullable User target) {
        final String reference = Constants.DESCRIPTIONS + "challenge.requirements.";

        String environment;

        if (challenge.getEnvironment().isEmpty() || challenge.getEnvironment().size() == 3) {
            // If challenge can be completed everywhere, do not display requirement.
            environment = "";
        } else if (challenge.getEnvironment().size() == 1) {
            environment = this.user.getTranslationOrNothing(reference + "environment-single",
                    Constants.PARAMETER_ENVIRONMENT,
                    Utils.prettifyObject(challenge.getEnvironment().iterator().next(), this.user));
        } else {
            StringBuilder builder = new StringBuilder();
            builder.append(this.user.getTranslationOrNothing(reference + "environment-title"));
            challenge.getEnvironment().stream().sorted().forEach(en -> {
                builder.append("\n");
                builder.append(this.user.getTranslationOrNothing(reference + "environment-single",
                        Constants.PARAMETER_ENVIRONMENT, Utils.prettifyObject(en, this.user)));
            });

            environment = builder.toString();
        }

        String permissions;

        if (!challenge.getRequirements().getRequiredPermissions().isEmpty()) {
            // Yes list duplication for complete menu.
            List<String> missingPermissions = challenge.getRequirements().getRequiredPermissions().stream()
                    .filter(permission -> target == null || !target.hasPermission(permission)).sorted().toList();

            StringBuilder permissionBuilder = new StringBuilder();

            if (missingPermissions.size() == 1) {
                permissionBuilder.append(this.user.getTranslationOrNothing(reference + "permission-single",
                        Constants.PARAMETER_PERMISSION, missingPermissions.getFirst()));
            } else if (!missingPermissions.isEmpty()) {
                permissionBuilder.append(this.user.getTranslationOrNothing(reference + "permissions-title"));
                missingPermissions.forEach(permission -> {
                    permissionBuilder.append("\n");
                    permissionBuilder.append(this.user.getTranslationOrNothing(reference + "permissions-list",
                            Constants.PARAMETER_PERMISSION, permission));
                });
            }

            permissions = permissionBuilder.toString();
        } else {
            permissions = "";
        }

        String typeRequirement = switch (challenge.getChallengeType()) {
        case INVENTORY_TYPE -> this.generateInventoryChallenge(challenge.getRequirements());
        case ISLAND_TYPE -> this.generateIslandChallenge(challenge.getRequirements());
        case OTHER_TYPE -> this.generateOtherChallenge(challenge.getRequirements());
        case STATISTIC_TYPE -> this.generateStatisticChallenge(challenge.getRequirements());
        };

        return this.user.getTranslationOrNothing(reference + "lore", Constants.PARAMETER_ENVIRONMENT, environment,
                "[type-requirement]", typeRequirement, "[permissions]", permissions);
    }

    /**
     * This method generates lore message for island requirement.
     * 
     * @param requirement Island Requirement.
     * @return Requirement lore message.
     */
    private String generateIslandChallenge(IslandRequirements requirement) {
        final String reference = Constants.DESCRIPTIONS + "challenge.requirements.island.";

        // Required Blocks
        StringBuilder blocks = new StringBuilder();
        blocks.append(getBlocksTagsDescription(requirement, reference));
        if (!requirement.getRequiredBlocks().isEmpty()) {
            requirement.getRequiredBlocks().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
                blocks.append("\n");

                if (entry.getValue() > 1) {
                    blocks.append(this.user.getTranslationOrNothing(reference + Constants.BLOCKS_VALUE,
                            Constants.PARAMETER_NUMBER, String.valueOf(entry.getValue()), Constants.PARAMETER_MATERIAL,
                            Utils.prettifyObject(entry.getKey(), this.user)));
                } else {
                    blocks.append(this.user.getTranslationOrNothing(reference + Constants.BLOCK_VALUE,
                            Constants.PARAMETER_MATERIAL, Utils.prettifyObject(entry.getKey(), this.user)));
                }
            });
        }
        // Add title if there is something here
        if (!blocks.isEmpty()) {
            blocks.insert(0, this.user.getTranslationOrNothing(reference + "blocks-title"));
        }

        StringBuilder entities = new StringBuilder();
        entities.append(getEntityTypeTagsDescription(requirement, reference));
        if (!requirement.getRequiredEntities().isEmpty()) {
            requirement.getRequiredEntities().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
                entities.append("\n");

                if (entry.getValue() > 1) {
                    entities.append(this.user.getTranslationOrNothing(reference + "entities-value",
                            Constants.PARAMETER_NUMBER, String.valueOf(entry.getValue()), Constants.PARAMETER_ENTITY,
                            Utils.prettifyObject(entry.getKey(), this.user)));
                } else {
                    entities.append(this.user.getTranslationOrNothing(reference + "entity-value",
                            Constants.PARAMETER_ENTITY, Utils.prettifyObject(entry.getKey(), this.user)));
                }
            });
        }
        // Add title if there is something here
        if (!entities.isEmpty()) {
            entities.insert(0, this.user.getTranslationOrNothing(reference + "entities-title"));
        }

        // Required biomes
        StringBuilder biomes = new StringBuilder();
        if (!requirement.getRequiredBiomes().isEmpty()) {
            biomes.append(this.user.getTranslationOrNothing(reference + "biomes-title"));
            requirement.getRequiredBiomes().stream().sorted().forEach(biomeKey -> {
                biomes.append("\n");
                biomes.append(this.user.getTranslationOrNothing(reference + "biome-value", "[biome]",
                        Utils.prettifyBiome(biomeKey)));
            });
        }

        String searchRadius = this.user.getTranslationOrNothing(reference + "search-radius", Constants.PARAMETER_NUMBER,
                String.valueOf(requirement.getSearchRadius()));

        String warningBlocks = requirement.isRemoveBlocks()
                ? this.user.getTranslationOrNothing(reference + "warning-block")
                : "";
        String warningEntities = requirement.isRemoveEntities()
                ? this.user.getTranslationOrNothing(reference + "warning-entity")
                : "";

        return this.user.getTranslationOrNothing(reference + "lore", "[blocks]", blocks.toString(), "[entities]",
                entities.toString(), "[biomes]", biomes.toString(),
                "[warning-block]", warningBlocks, "[warning-entity]", warningEntities, "[search-radius]", searchRadius);
    }

    private String getBlocksTagsDescription(IslandRequirements requirement, String reference) {
        String tags = "";
        if (!requirement.getRequiredMaterialTags().isEmpty()) {
            StringBuilder builder = new StringBuilder();
            requirement.getRequiredMaterialTags().entrySet().stream().limit(MAXSIZE).forEach(entry -> {
                builder.append("\n");

                if (entry.getValue() > 1) {
                    builder.append(this.user.getTranslationOrNothing(reference + Constants.BLOCKS_VALUE,
                            Constants.PARAMETER_NUMBER, String.valueOf(entry.getValue()), Constants.PARAMETER_MATERIAL,
                            Utils.prettifyObject(entry.getKey(), this.user)));
                } else {
                    builder.append(this.user.getTranslationOrNothing(reference + Constants.BLOCK_VALUE,
                            Constants.PARAMETER_MATERIAL, Utils.prettifyObject(entry.getKey(), this.user)));
                }
            });
            if (requirement.getRequiredMaterialTags().size() > MAXSIZE) {
                builder.append("...\n");
            }
            tags = builder.toString();
        }
        
        return tags;
    }
    
    private String getEntityTypeTagsDescription(IslandRequirements requirement, String reference) {
        String tags = "";
        if (!requirement.getRequiredEntityTypeTags().isEmpty()) {
            StringBuilder builder = new StringBuilder();
            requirement.getRequiredEntityTypeTags().entrySet().stream().limit(MAXSIZE).forEach(entry -> {
                builder.append("\n");

                if (entry.getValue() > 1) {
                    builder.append(this.user.getTranslationOrNothing(reference + Constants.BLOCKS_VALUE,
                            Constants.PARAMETER_NUMBER, String.valueOf(entry.getValue()), Constants.PARAMETER_MATERIAL,
                            Utils.prettifyObject(entry.getKey(), this.user)));
                } else {
                    builder.append(this.user.getTranslationOrNothing(reference + Constants.BLOCK_VALUE,
                            Constants.PARAMETER_MATERIAL, Utils.prettifyObject(entry.getKey(), this.user)));
                }
            });
            if (requirement.getRequiredEntityTypeTags().size() > MAXSIZE) {
                builder.append("...\n");
            }

            tags = builder.toString();
        }
        
        return tags;
    }


    /**
     * This method generates lore message for inventory requirement.
     * 
     * @param requirement Inventory Requirement.
     * @return Requirement lore message.
     */
    private String generateInventoryChallenge(InventoryRequirements requirement) {
        final String reference = Constants.DESCRIPTIONS + "challenge.requirements.inventory.";

        String items;

        if (!requirement.getRequiredItems().isEmpty()) {
            StringBuilder builder = new StringBuilder();
            builder.append(this.user.getTranslationOrNothing(reference + Constants.ITEM_TITLE));
            Utils.groupEqualItems(requirement.getRequiredItems(), requirement.getIgnoreMetaData()).stream()
                    .sorted(Comparator.comparing(ItemStack::getType)).forEach(itemStack -> {
                        builder.append("\n");

                        if (itemStack.getAmount() > 1) {
                            builder.append(this.user.getTranslationOrNothing(reference + Constants.ITEMS_VALUE, Constants.PARAMETER_NUMBER,
                                    String.valueOf(itemStack.getAmount()), Constants.PARAMETER_ITEM,
                                    Utils.prettifyObject(itemStack, this.user)));
                        } else {
                            builder.append(this.user.getTranslationOrNothing(reference + Constants.ITEM_VALUE, Constants.PARAMETER_ITEM,
                                    Utils.prettifyObject(itemStack, this.user)));
                        }
                    });

            items = builder.toString();
        } else {
            items = "";
        }

        String warning = requirement.isTakeItems() ? this.user.getTranslationOrNothing(reference + "warning") : "";

        return this.user.getTranslationOrNothing(reference + "lore", Constants.PARAMETER_ITEMS, items, "[warning]", warning);
    }

    /**
     * This method generates lore message for other requirement.
     * 
     * @param requirement Other Requirement.
     * @return Requirement lore message.
     */
    private String generateOtherChallenge(OtherRequirements requirement) {
        final String reference = Constants.DESCRIPTIONS + "challenge.requirements.other.";

        String experience = requirement.getRequiredExperience() <= 0 ? ""
                : this.user.getTranslationOrNothing(reference + Constants.EXPERIENCE_KEY, Constants.PARAMETER_NUMBER,
                        String.valueOf(requirement.getRequiredExperience()));

        String experienceWarning = requirement.getRequiredExperience() > 0 && requirement.isTakeExperience()
                ? this.user.getTranslationOrNothing(reference + "experience-warning")
                : "";

        String money = !this.addon.isEconomyProvided() || requirement.getRequiredMoney() <= 0 ? ""
                : this.user.getTranslationOrNothing(reference + Constants.MONEY_KEY, Constants.PARAMETER_NUMBER,
                        String.valueOf(requirement.getRequiredMoney()));

        String moneyWarning = this.addon.isEconomyProvided() && requirement.getRequiredMoney() > 0
                && requirement.isTakeMoney() ? this.user.getTranslationOrNothing(reference + "money-warning") : "";

        String level = !this.addon.isLevelProvided() || requirement.getRequiredIslandLevel() <= 0 ? ""
                : this.user.getTranslationOrNothing(reference + "level", Constants.PARAMETER_NUMBER,
                        String.valueOf(requirement.getRequiredIslandLevel()));

        return this.user.getTranslationOrNothing(reference + "lore", Constants.PARAMETER_EXPERIENCE, experience, "[experience-warning]",
                experienceWarning, Constants.PARAMETER_MONEY, money, "[money-warning]", moneyWarning, "[level]", level);
    }

    /**
     * This method generates lore message for Statistic requirements.
     * 
     * @param requirement Statistic Requirement.
     * @return Requirement lore message.
     */
    private String generateStatisticChallenge(StatisticRequirements requirement) {
        final String reference = Constants.DESCRIPTIONS + "challenge.requirements.statistic.";

        if (requirement.getRequiredStatistics().isEmpty()) {
            // Challenges by default comes with empty statistic field.
            return "";
        }

        StringBuilder statistics = new StringBuilder();
        for (StatisticRec s : requirement.getRequiredStatistics()) {
            String statistic = switch (s.statistic().getType()) {
            case UNTYPED -> this.user.getTranslationOrNothing(reference + "statistic", Constants.PARAMETER_STATISTIC,
                    Utils.prettifyObject(s.statistic(), this.user), Constants.PARAMETER_NUMBER, String.valueOf(s.amount()));
        case ITEM, BLOCK -> {
                if (s.amount() > 1) {
                    yield this.user.getTranslationOrNothing(reference + "multiple-target", Constants.PARAMETER_STATISTIC,
                            Utils.prettifyObject(s.statistic(), this.user), Constants.PARAMETER_NUMBER, String.valueOf(s.amount()),
                            Constants.PARAMETER_TARGET, Utils.prettifyObject(s.material(), this.user));
            } else {
                    yield this.user.getTranslationOrNothing(reference + "single-target", Constants.PARAMETER_STATISTIC,
                            Utils.prettifyObject(s.statistic(), this.user), Constants.PARAMETER_TARGET,
                            Utils.prettifyObject(s.material(), this.user));
            }
        }
        case ENTITY -> {
                if (s.amount() > 1) {
                    yield this.user.getTranslationOrNothing(reference + "multiple-target", Constants.PARAMETER_STATISTIC,
                            Utils.prettifyObject(s.statistic(), this.user), Constants.PARAMETER_NUMBER, String.valueOf(s.amount()),
                            Constants.PARAMETER_TARGET, Utils.prettifyObject(s.entity(), this.user));
            } else {
                    yield this.user.getTranslationOrNothing(reference + "single-target", Constants.PARAMETER_STATISTIC,
                            Utils.prettifyObject(s.statistic(), this.user), Constants.PARAMETER_TARGET,
                            Utils.prettifyObject(s.entity(), this.user));
            }
        }
            };

            String warning = Boolean.TRUE.equals(s.reduceStatistic()) ? this.user.getTranslationOrNothing(reference + "warning")
                    : "";
            statistics.append(this.user.getTranslationOrNothing(reference + "lore", Constants.PARAMETER_STATISTIC, statistic, "[warning]",
                    warning));
            statistics.append("\n");

        }
        return statistics.toString();
    }

    /**
     * This message generates challenge status description.
     * 
     * @param completedOnce   Indicate that challenge is completed at least one
     *                        time.
     * @param completedAll    Indicate that challenge is not repeatable anymore.
     * @param completionCount Number of completion count.
     * @param maxCompletions  Number of max completion count.
     * @return String with a text that will be generated for status.
     */
    private String generateChallengeStatus(boolean completedOnce, boolean completedAll, long completionCount,
            int maxCompletions) {
        final String reference = Constants.DESCRIPTIONS + "challenge.status.";

        if (completedAll) {
            if (maxCompletions > 1) {
                return this.user.getTranslationOrNothing(reference + "completed-times-reached", Constants.PARAMETER_MAX,
                        String.valueOf(maxCompletions));
            } else {
                return this.user.getTranslationOrNothing(reference + "completed");
            }
        } else if (completedOnce) {
            if (maxCompletions > 0) {
                return this.user.getTranslationOrNothing(reference + "completed-times-of", Constants.PARAMETER_MAX,
                        String.valueOf(maxCompletions), Constants.PARAMETER_NUMBER, String.valueOf(completionCount));
            } else {
                return this.user.getTranslationOrNothing(reference + "completed-times", Constants.PARAMETER_NUMBER,
                        String.valueOf(completionCount));
            }
        } else {
            return "";
        }
    }

    /**
     * This method creates reward lore text.
     * 
     * @param challenge   Challenge which reward lore must be generated.
     * @param isRepeating Boolean that indicate if it is repeating reward or first
     *                    time.
     * @return Reward text.
     */
    private String generateRewards(Challenge challenge, boolean isRepeating) {
        if (isRepeating) {
            return this.generateRepeatReward(challenge);
        } else {
            return this.generateReward(challenge);
        }
    }

    /**
     * This method creates the lore text of reward items.
     *
     * @param reference Translation reference of the rewards.
     * @param rewardItems Reward items.
     * @param ignoreMetaData Materials whose meta data is ignored.
     * @return Item text, or empty string if there are no items.
     */
    private String generateItemList(String reference, List<ItemStack> rewardItems, Set<Material> ignoreMetaData)
    {
        if (rewardItems.isEmpty()) {
            return "";
        }

        StringBuilder builder = new StringBuilder();
        builder.append(this.user.getTranslationOrNothing(reference + Constants.ITEM_TITLE));
        Utils.groupEqualItems(rewardItems, ignoreMetaData).stream()
                .sorted(Comparator.comparing(ItemStack::getType)).forEach(itemStack -> {
                    builder.append("\n");

                    if (itemStack.getAmount() > 1) {
                        builder.append(this.user.getTranslationOrNothing(reference + Constants.ITEMS_VALUE, Constants.PARAMETER_NUMBER,
                                String.valueOf(itemStack.getAmount()), Constants.PARAMETER_ITEM,
                                Utils.prettifyObject(itemStack, this.user)));
                    } else {
                        builder.append(this.user.getTranslationOrNothing(reference + Constants.ITEM_VALUE, Constants.PARAMETER_ITEM,
                                Utils.prettifyObject(itemStack, this.user)));
                    }
                });

        return builder.toString();
    }

    /**
     * This method creates the lore text of reward commands.
     *
     * @param reference Translation reference of the rewards.
     * @param rewardCommands Reward commands.
     * @return Command text, or empty string if there are no commands.
     */
    private String generateCommandList(String reference, List<String> rewardCommands)
    {
        if (rewardCommands.isEmpty()) {
            return "";
        }

        StringBuilder builder = new StringBuilder();
        builder.append(this.user.getTranslationOrNothing(reference + Constants.COMMANDS_TITLE));

        rewardCommands.forEach(command -> builder.append("\n").append(this.user
                .getTranslationOrNothing(reference + Constants.COMMAND_KEY, Constants.PARAMETER_COMMAND, command)));

        return builder.toString();
    }

    /**
     * This method creates repeat reward lore text.
     * 
     * @param challenge Challenge which reward lore must be generated.
     * @return Reward text.
     */
    private String generateRepeatReward(Challenge challenge) {
        final String reference = Constants.DESCRIPTIONS + "challenge.rewards.";

        String items = this.generateItemList(reference, challenge.getRepeatItemReward(), challenge.getIgnoreRewardMetaData());

        String experience = challenge.getRepeatExperienceReward() <= 0 ? ""
                : this.user.getTranslationOrNothing(reference + Constants.EXPERIENCE_KEY, Constants.PARAMETER_NUMBER,
                        String.valueOf(challenge.getRepeatExperienceReward()));

        String money = !this.addon.isEconomyProvided() || challenge.getRepeatMoneyReward() <= 0 ? ""
                : this.user.getTranslationOrNothing(reference + Constants.MONEY_KEY, Constants.PARAMETER_NUMBER,
                        addon.getPlugin().getVault().map(v -> v.format(challenge.getRepeatMoneyReward()))
                                .orElse(String.valueOf(challenge.getRepeatMoneyReward())));

        String commands = this.generateCommandList(reference, challenge.getRepeatRewardCommands());

        if (challenge.getRepeatRewardText().isEmpty() && items.isEmpty() && experience.isEmpty() && money.isEmpty()
                && commands.isEmpty()) {
            // If everything is empty, do not return anything.
            return "";
        }

        String rewardText = this.user
                .getTranslationOrNothing(Constants.CHALLENGES_CHALLENGES + challenge.getUniqueId() + ".repeat-reward-text");

        if (rewardText.isEmpty()) {
            rewardText = wrapToWidth(Util.translateColorCodes(Utils.applyDefaultColor(
                    String.join("\n", challenge.getRepeatRewardText()),
                    this.addon.getChallengesSettings().getRewardTextColor())), 30);
        }

        return this.user.getTranslationOrNothing(reference + "lore", Constants.PARAMETER_TEXT, rewardText, Constants.PARAMETER_ITEMS, items,
                Constants.PARAMETER_EXPERIENCE, experience, Constants.PARAMETER_MONEY, money, Constants.PARAMETER_COMMANDS, commands);
    }

    /**
     * This method creates reward lore text.
     *
     * @param challenge Challenge which reward lore must be generated.
     * @return Reward text.
     */
    private String generateReward(Challenge challenge) {
        final String reference = Constants.DESCRIPTIONS + "challenge.rewards.";

        String items = challenge.isHideRewardItems() ? "" : this.generateItemList(reference, challenge.getRewardItems(), challenge.getIgnoreRewardMetaData());

        String experience = challenge.getRewardExperience() <= 0 ? ""
                : this.user.getTranslationOrNothing(reference + Constants.EXPERIENCE_KEY, Constants.PARAMETER_NUMBER,
                        String.valueOf(challenge.getRewardExperience()));

        String money = !this.addon.isEconomyProvided() || challenge.getRewardMoney() <= 0 ? ""
                : this.user.getTranslationOrNothing(reference + Constants.MONEY_KEY, Constants.PARAMETER_NUMBER,
                        addon.getPlugin().getVault().map(v -> v.format(challenge.getRewardMoney()))
                                .orElse(String.valueOf(challenge.getRewardMoney())));

        String commands = this.generateCommandList(reference, challenge.getRewardCommands());

        if (challenge.getRewardText().isEmpty() && items.isEmpty() && experience.isEmpty() && money.isEmpty()
                && commands.isEmpty()) {
            // If everything is empty, do not return anything.
            return "";
        }

        String rewardText = this.user
                .getTranslationOrNothing(Constants.CHALLENGES_CHALLENGES + challenge.getUniqueId() + ".reward-text");

        if (rewardText.isEmpty()) {
            rewardText = wrapToWidth(Util.translateColorCodes(Utils.applyDefaultColor(
                    String.join("\n", challenge.getRewardText()),
                    this.addon.getChallengesSettings().getRewardTextColor())), 30);
        }

        return this.user.getTranslationOrNothing(reference + "lore", Constants.PARAMETER_TEXT, rewardText, Constants.PARAMETER_ITEMS, items,
                Constants.PARAMETER_EXPERIENCE, experience, Constants.PARAMETER_MONEY, money, Constants.PARAMETER_COMMANDS, commands);
    }

    /**
     * This method generates level description string.
     * 
     * @param level Level which string must be generated.
     * @return List with generated description.
     */
    protected List<String> generateLevelDescription(ChallengeLevel level) {
        final String reference = Constants.DESCRIPTIONS + "level.";

        // Non-memory optimal code used for easier debugging and nicer code layout for
        // my eye :)
        // Get status in single string
        String status = "";
        // Get per-user waiver amount
        int waiverAdd = user.getPermissionValue(
                addon.getPlugin().getIWM().getPermissionPrefix(world) + "challenges.waiver-add", 0);
        if (waiverAdd < 0) {
            waiverAdd = 0;
        }
        waiverAdd += level.getWaiverAmount();
        // Get requirements in single string
        String waiver = this.manager.isLastLevel(level, this.world) ? ""
                : this.user.getTranslationOrNothing(reference + "waiver", Constants.PARAMETER_NUMBER,
                        String.valueOf(waiverAdd));
        // Get rewards in single string
        String rewards = this.generateReward(level);

        String returnString = this.user.getTranslation(reference + "lore", Constants.PARAMETER_TEXT,
                Util.translateColorCodes(level.getUnlockMessage()), "[waiver]", waiver, Constants.PARAMETER_REWARDS, rewards,
                Constants.PARAMETER_STATUS, status);

        // Remove empty lines and returns as a list.

        return Arrays.stream(returnString.replaceAll(Constants.BLANK_LINE_REGEX, "").split("\n"))
                .toList();
    }

    /**
     * This method generates level description string.
     *
     * @param levelStatus Level which string must be generated.
     * @param user        User who calls generation.
     * @return List with generated description.
     */
    protected List<String> generateLevelDescription(LevelStatus levelStatus, User user) {
        ChallengeLevel level = levelStatus.getLevel();

        final String reference = Constants.DESCRIPTIONS + "level.";

        // Non-memory optimal code used for easier debugging and nicer code layout for
        // my eye :)
        // Get status in single string
        String status = this.generateLevelStatus(levelStatus);
        // Get per-user waiver amount
        int waiverAdd = user
                .getPermissionValue(addon.getPlugin().getIWM().getPermissionPrefix(world) + "challenges.waiver-add", 0);
        if (waiverAdd < 0) {
            waiverAdd = 0;
        }
        waiverAdd += level.getWaiverAmount();
        // Get requirements in single string
        String waiver = this.manager.isLastLevel(level, this.world) || !levelStatus.isUnlocked()
                || levelStatus.isComplete() ? ""
                        : this.user.getTranslationOrNothing(reference + "waiver", Constants.PARAMETER_NUMBER,
                                String.valueOf(waiverAdd));
        // Get rewards in single string
        String rewards = levelStatus.isUnlocked() ? this.generateReward(level) : "";

        String description = this.user
                .getTranslationOrNothing("challenges.levels." + level.getUniqueId() + ".description");

        if (description.isEmpty() && levelStatus.isUnlocked()) {
            // Only fall back to the unlock ("Congratulations...") message once the level is
            // actually unlocked. A locked level keeps its "locked / N challenges to go" status.
            description = Util.translateColorCodes(String.join("\n", level.getUnlockMessage()));
        }

        String returnString = this.user.getTranslation(reference + "lore", Constants.PARAMETER_TEXT, description, "[waiver]", waiver,
                Constants.PARAMETER_REWARDS, rewards, Constants.PARAMETER_STATUS, status);

        // Remove empty lines and returns as a list.

        return Arrays.stream(returnString.replaceAll(Constants.BLANK_LINE_REGEX, "").split("\n"))
                .toList();
    }

    /**
     * This method generates level status description.
     * 
     * @param levelStatus Level status which description must be generated.
     * @return Level status text.
     */
    private String generateLevelStatus(LevelStatus levelStatus) {
        final String reference = Constants.DESCRIPTIONS + "level.status.";

        if (!levelStatus.isUnlocked()) {
            return this.user.getTranslationOrNothing(reference + "locked") + "\n"
                    + this.user.getTranslationOrNothing(reference + "missing-challenges", Constants.PARAMETER_NUMBER,
                            String.valueOf(levelStatus.getNumberOfChallengesStillToDo()));
        } else if (levelStatus.isComplete()) {
            return this.user.getTranslationOrNothing(reference + "completed");
        } else {
            ChallengeLevel level = levelStatus.getLevel();
            List<Challenge> challengeList = this.addon.getChallengesManager().getLevelChallenges(level);

            // Check if unlock message should appear.
            int doneChallenges = (int) challengeList.stream().filter(challenge -> this.addon.getChallengesManager()
                    .isChallengeComplete(user.getUniqueId(), world, challenge)).count();

            return this.user.getTranslation(reference + "completed-challenges-of", Constants.PARAMETER_NUMBER,
                    String.valueOf(doneChallenges), "[max]", String.valueOf(challengeList.size()));
        }
    }

    /**
     * This method creates reward lore text.
     * 
     * @param level ChallengeLevel which reward lore must be generated.
     * @return Reward text.
     */
    private String generateReward(ChallengeLevel level) {
        final String reference = Constants.DESCRIPTIONS + "level.rewards.";

        String items = this.generateItemList(reference, level.getRewardItems(), level.getIgnoreRewardMetaData());

        String experience = level.getRewardExperience() <= 0 ? ""
                : this.user.getTranslationOrNothing(reference + Constants.EXPERIENCE_KEY, Constants.PARAMETER_NUMBER,
                        String.valueOf(level.getRewardExperience()));

        String money = !this.addon.isEconomyProvided() || level.getRewardMoney() <= 0 ? ""
                : this.user.getTranslationOrNothing(reference + Constants.MONEY_KEY, Constants.PARAMETER_NUMBER,
                        String.valueOf(level.getRewardMoney()));

        String commands = this.generateCommandList(reference, level.getRewardCommands());

        if (level.getRewardText().isEmpty() && items.isEmpty() && experience.isEmpty() && money.isEmpty()
                && commands.isEmpty()) {
            // If everything is empty, do not return anything.
            return "";
        }

        String rewardText = this.user
                .getTranslationOrNothing("challenges.levels." + level.getUniqueId() + ".reward-text");

        if (rewardText.isEmpty()) {
            rewardText = wrapToWidth(Util.translateColorCodes(String.join("\n", level.getRewardText())), 30);
        }

        return this.user.getTranslationOrNothing(reference + "lore", Constants.PARAMETER_TEXT, rewardText, Constants.PARAMETER_ITEMS, items,
                Constants.PARAMETER_EXPERIENCE, experience, Constants.PARAMETER_MONEY, money, Constants.PARAMETER_COMMANDS, commands);
    }

    // ---------------------------------------------------------------------
    // Section: Utilities
    // ---------------------------------------------------------------------


    /**
     * Word-wraps {@code text} so that no visible line exceeds {@code width} characters.
     * MiniMessage tags ({@code <tag>}) and legacy §x codes are excluded from the width
     * measurement. Existing newlines in the source text are preserved as line breaks.
     *
     * @param text  the text to wrap (may contain {@code \n} and formatting tags)
     * @param width maximum visible characters per line
     * @return the wrapped text with lines joined by {@code \n}
     */
    private static String wrapToWidth(String text, int width)
    {
        if (text == null || text.isEmpty())
        {
            return text == null ? "" : text;
        }

        List<String> result = new ArrayList<>();

        for (String line : text.split("\n", -1))
        {
            if (line.isEmpty())
            {
                result.add("");
                continue;
            }

            wrapLine(line, width, result);
        }

        return String.join("\n", result);
    }


    /**
     * Word-wraps a single line.
     *
     * @param line the line to wrap
     * @param width maximum visible characters per line
     * @param result list where the wrapped lines are added
     */
    private static void wrapLine(String line, int width, List<String> result)
    {
        StringBuilder current = new StringBuilder();

        for (String word : line.split("\\s+"))
        {
            if (word.isEmpty())
            {
                continue;
            }

            int currentLen = stripFormatting(current.toString()).length();
            int wordLen    = stripFormatting(word).length();

            if (currentLen == 0)
            {
                current.append(word);
            }
            else if (currentLen + 1 + wordLen <= width)
            {
                current.append(' ').append(word);
            }
            else
            {
                result.add(current.toString());
                current.setLength(0);
                current.append(word);
            }
        }

        if (!current.isEmpty())
        {
            result.add(current.toString());
        }
    }


    /** Strips MiniMessage {@code <tag>} sequences and legacy {@code §x} codes. */
    private static String stripFormatting(String text)
    {
        return text.replaceAll("<[^>]+>", "").replaceAll("§[0-9a-fk-orA-FK-OR]", "");
    }


    // ---------------------------------------------------------------------
    // Section: Variables
    // ---------------------------------------------------------------------

    /**
     * This variable stores parent gui.
     */
    @Nullable
    protected final CommonPanel parentPanel;

    /**
     * Variable stores Challenges addon.
     */
    protected final ChallengesAddon addon;

    /**
     * Variable stores Challenges addon manager.
     */
    protected final ChallengesManager manager;

    /**
     * Variable stores world in which panel is referred to.
     */
    protected final World world;

    /**
     * Variable stores user who created this panel.
     */
    protected final User user;

    /**
     * Variable stores top label of command from which panel was called.
     */
    protected final String topLabel;

    /**
     * Variable stores permission prefix of command from which panel was called.
     */
    protected final String permissionPrefix;

    /**
     * This object holds PanelItem that allows to return to previous panel.
     */
    protected PanelItem returnButton;
}
