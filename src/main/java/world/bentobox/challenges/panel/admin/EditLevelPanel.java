package world.bentobox.challenges.panel.admin;


import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.ItemStack;

import lv.id.bonne.panelutils.PanelUtils;
import world.bentobox.bentobox.api.panels.PanelItem;
import world.bentobox.bentobox.api.panels.PanelListener;
import world.bentobox.bentobox.api.panels.builders.PanelBuilder;
import world.bentobox.bentobox.api.panels.builders.PanelItemBuilder;
import world.bentobox.bentobox.api.user.User;
import world.bentobox.bentobox.util.Util;
import world.bentobox.challenges.ChallengesAddon;
import world.bentobox.challenges.database.object.Challenge;
import world.bentobox.challenges.database.object.ChallengeLevel;
import world.bentobox.challenges.managers.ChallengesManager;
import world.bentobox.challenges.panel.CommonPagedPanel;
import world.bentobox.challenges.panel.CommonPanel;
import world.bentobox.challenges.panel.ConversationUtils;
import world.bentobox.challenges.panel.util.ChallengeSelector;
import world.bentobox.challenges.panel.util.ItemSelector;
import world.bentobox.challenges.panel.util.MultiBlockSelector;
import world.bentobox.challenges.panel.util.UnifiedMultiSelector;
import world.bentobox.challenges.utils.Constants;
import world.bentobox.challenges.utils.Utils;


/**
 * This class contains all necessary elements to create Levels Edit GUI.
 */
public class EditLevelPanel extends CommonPagedPanel<Challenge>
{
    // ---------------------------------------------------------------------
    // Section: Constructors
    // ---------------------------------------------------------------------


    /**
     * @param addon Addon where panel operates.
     * @param world World from which panel was created.
     * @param user User who created panel.
     * @param topLabel Command top label which creates panel (f.e. island or ai)
     * @param permissionPrefix Command permission prefix (f.e. bskyblock.)
     * @param challengeLevel ChallengeLevel that must be edited.
     */
    private EditLevelPanel(ChallengesAddon addon,
        User user,
        World world,
        String topLabel,
        String permissionPrefix,
        ChallengeLevel challengeLevel)
    {
        super(addon, user, world, topLabel, permissionPrefix);
        this.challengeLevel = challengeLevel;
        this.currentMenuType = MenuType.PROPERTIES;
    }


    /**
     * @param challengeLevel ChallengeLevel that must be edited.
     */
    private EditLevelPanel(CommonPanel parentGUI, ChallengeLevel challengeLevel)
    {
        super(parentGUI);
        this.challengeLevel = challengeLevel;
        this.currentMenuType = MenuType.PROPERTIES;
    }


    /**
     * Open the Challenges Level Edit GUI.
     *
     * @param addon the addon
     * @param world the world
     * @param user the user
     * @param topLabel the top label
     * @param permissionPrefix the permission prefix
     * @param level - level that needs editing
     */
    public static void open(ChallengesAddon addon,
        User user,
        World world,
        String topLabel,
        String permissionPrefix,
        ChallengeLevel level)
    {
        new EditLevelPanel(addon, user, world, topLabel, permissionPrefix, level).build();
    }


    /**
     * Open the Challenges Level Edit GUI.
     *
     * @param panel - Parent Panel
     * @param level - level that needs editing
     */
    public static void open(CommonPanel panel,  ChallengeLevel level)
    {
        new EditLevelPanel(panel, level).build();
    }


    // ---------------------------------------------------------------------
    // Section: Methods
    // ---------------------------------------------------------------------


    /**
     * This method is called when filter value is updated.
     */
    @Override
    protected void updateFilters()
    {
        // Do nothing here.
    }


    /**
     * This method builds all necessary elements in GUI panel.
     */
    @Override
    protected void build()
    {
        PanelBuilder panelBuilder = new PanelBuilder().user(this.user).name(
            this.user.getTranslation(Constants.TITLE + "edit-level",
                "[level]", this.challengeLevel.getFriendlyName()));

        PanelUtils.fillBorder(panelBuilder);

        panelBuilder.item(2, this.createMenuButton(MenuType.PROPERTIES));
        panelBuilder.item(4, this.createMenuButton(MenuType.REWARDS));
        panelBuilder.item(6, this.createMenuButton(MenuType.CHALLENGES));

        if (this.currentMenuType.equals(MenuType.PROPERTIES))
        {
            this.buildMainPropertiesPanel(panelBuilder);
        }
        else if (this.currentMenuType.equals(MenuType.CHALLENGES))
        {
            this.buildChallengesPanel(panelBuilder);
        }
        else if (this.currentMenuType.equals(MenuType.REWARDS))
        {
            this.buildRewardsPanel(panelBuilder);
        }

        panelBuilder.item(44, this.returnButton);

        // Save challenge level every time this gui is build.
        // It will ensure that changes are stored in database.
        this.addon.getChallengesManager().saveLevel(this.challengeLevel);

        panelBuilder.build();
    }


    /**
     * This class populate LevelsEditGUI with main level settings.
     * @param panelBuilder PanelBuilder where icons must be added.
     */
    private void buildMainPropertiesPanel(PanelBuilder panelBuilder)
    {
        panelBuilder.listener(new IconChanger());

        panelBuilder.item(10, this.createButton(Button.NAME));

        panelBuilder.item(19, this.createButton(Button.ICON));
        panelBuilder.item(28, this.createButton(Button.LOCKED_ICON));
        panelBuilder.item(22, this.createButton(Button.DESCRIPTION));
        panelBuilder.item(25, this.createButton(Button.ORDER));

        panelBuilder.item(31, this.createButton(Button.WAIVER_AMOUNT));
    }


    /**
     * This class populate LevelsEditGUI with level rewards.
     * @param panelBuilder PanelBuilder where icons must be added.
     */
    private void buildRewardsPanel(PanelBuilder panelBuilder)
    {
        panelBuilder.item(12, this.createButton(Button.REWARD_TEXT));
        panelBuilder.item(21, this.createButton(Button.REWARD_COMMANDS));

        panelBuilder.item(13, this.createButton(Button.REWARD_ITEMS));
        panelBuilder.item(22, this.createButton(Button.REWARD_EXPERIENCE));
        panelBuilder.item(31, this.createButton(Button.REWARD_MONEY));
        panelBuilder.item(40, this.createButton(Button.REWARD_ISLAND_LEVEL));

        if (!this.challengeLevel.getRewardItems().isEmpty())
        {
            panelBuilder.item(33, this.createButton(Button.ADD_IGNORED_META));
        }

        if (!this.challengeLevel.getIgnoreRewardMetaData().isEmpty())
        {
            panelBuilder.item(34, this.createButton(Button.REMOVE_IGNORED_META));
        }
    }


    /**
     * This class populate LevelsEditGUI with level challenges.
     * @param panelBuilder PanelBuilder where icons must be added.
     */
    private void buildChallengesPanel(PanelBuilder panelBuilder)
    {
        List<Challenge> challengeList = this.addon.getChallengesManager().
            getLevelChallenges(this.challengeLevel, true).stream().
            filter(challenge -> this.searchString.isBlank() ||
                challenge.getFriendlyName().toLowerCase().contains(this.searchString.toLowerCase()) ||
                challenge.getUniqueId().toLowerCase().contains(this.searchString.toLowerCase()) ||
                challenge.getChallengeType().name().toLowerCase().contains(this.searchString)).
            toList();

        this.populateElements(panelBuilder, challengeList);

        panelBuilder.item(39, this.createButton(Button.ADD_CHALLENGES));
        panelBuilder.item(41, this.createButton(Button.REMOVE_CHALLENGES));
    }


    // ---------------------------------------------------------------------
    // Section: Other methods
    // ---------------------------------------------------------------------


    /**
     * This method creates top menu buttons, that allows to switch "tabs".
     * @param menuType Menu Type which button must be constructed.
     * @return PanelItem that represents given menu type.
     */
    private PanelItem createMenuButton(MenuType menuType)
    {
        final String reference = Constants.BUTTON + menuType.name().toLowerCase() + ".";

        final String name = this.user.getTranslation(reference + "name");
        final List<String> description = new ArrayList<>(3);
        description.add(this.user.getTranslation(reference + "description"));
        description.add("");
        description.add(this.user.getTranslation(Constants.TIPS + "click-to-select"));

        ItemStack icon;
        boolean glow;
        PanelItem.ClickHandler clickHandler;

        switch (menuType)
        {
            case PROPERTIES -> {
                icon = new ItemStack(Material.CRAFTING_TABLE);
                clickHandler = (panel, user, clickType, slot) -> {
                    this.currentMenuType = MenuType.PROPERTIES;
                    this.build();

                    return true;
                };
                glow = this.currentMenuType.equals(MenuType.PROPERTIES);
            }
            case CHALLENGES -> {
                icon = new ItemStack(Material.RAIL);
                clickHandler = (panel, user, clickType, slot) -> {
                    this.currentMenuType = MenuType.CHALLENGES;
                    this.build();

                    return true;
                };
                glow = this.currentMenuType.equals(MenuType.CHALLENGES);
            }
            case REWARDS -> {
                icon = new ItemStack(Material.DROPPER);
                clickHandler = (panel, user, clickType, slot) -> {
                    this.currentMenuType = MenuType.REWARDS;
                    this.build();

                    return true;
                };
                glow = this.currentMenuType.equals(MenuType.REWARDS);
            }
            default -> {
                icon = new ItemStack(Material.PAPER);
                clickHandler = null;
                glow = false;
            }
        }

        return new PanelItemBuilder().
            icon(icon).
            name(name).
            description(description).
            glow(glow).
            clickHandler(clickHandler).
            build();
    }


    /**
     * This method creates given challenge icon. On click it should open Edit Challenge GUI.
     * @param challenge Challenge which icon must be created.
     * @return PanelItem that represents given challenge.
     */
    @Override
    protected PanelItem createElementButton(Challenge challenge)
    {
        return new PanelItemBuilder().
            name(Util.translateColorCodes(challenge.getFriendlyName())).
            description(this.generateChallengeDescription(challenge, null)).
            description("").
            description(this.user.getTranslation(Constants.TIPS + "click-to-edit")).
            icon(challenge.getIcon()).
            clickHandler((panel, user, clickType, slot) -> {
                // Open challenges edit screen.
                EditChallengePanel.open(this, challenge);
                return true;
            }).
            glow(!challenge.isDeployed()).
            build();
    }


    /**
     * This method creates buttons for default main menu.
     * @param button Button which panel item must be created.
     * @return PanelItem that represents given button.
     */
    private PanelItem createButton(Button button)
    {
        final String reference = Constants.BUTTON + button.name().toLowerCase() + ".";

        final String name = this.user.getTranslation(reference + "name");
        final List<String> description = new ArrayList<>(3);
        description.add(this.user.getTranslation(reference + "description"));

        PanelItemBuilder builder = new PanelItemBuilder().name(name);

        switch (button)
        {
            case REWARD_TEXT -> this.fillRewardTextButton(builder, description, reference);
            case REWARD_ITEMS -> this.fillRewardItemsButton(builder, description, reference);
            case REWARD_EXPERIENCE -> this.fillRewardExperienceButton(builder, description, reference);
            case REWARD_MONEY -> this.fillRewardMoneyButton(builder, description, reference);
            case REWARD_ISLAND_LEVEL -> this.fillRewardIslandLevelButton(builder, description, reference);
            case REWARD_COMMANDS -> this.fillRewardCommandsButton(builder, description, reference);
            case ADD_IGNORED_META -> this.fillAddIgnoredMetaButton(builder, description, reference);
            case REMOVE_IGNORED_META -> this.fillRemoveIgnoredMetaButton(builder, description);
            case NAME -> this.fillNameButton(builder, description, reference);
            case DESCRIPTION -> this.fillDescriptionButton(builder, description, reference);
            case ICON, LOCKED_ICON -> this.fillIconButton(builder, description, button);
            case ORDER -> this.fillOrderButton(builder, description, reference);
            case WAIVER_AMOUNT -> this.fillWaiverAmountButton(builder, description, reference);
            case ADD_CHALLENGES -> this.fillAddChallengesButton(builder, description);
            case REMOVE_CHALLENGES -> this.fillRemoveChallengesButton(builder, description);
            default -> builder.icon(new ItemStack(Material.PAPER));
        }

        return builder.description(description).build();
    }


    /**
     * Fills the REWARD_TEXT button.
     */
    private void fillRewardTextButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        builder.icon(new ItemStack(Material.WRITTEN_BOOK));

        description.add(this.user.getTranslation(reference + Constants.VALUE_KEY));
        description.add(Util.translateColorCodes(this.challengeLevel.getRewardText()));

        builder.clickHandler(this.listInput(
            () -> this.challengeLevel.getRewardText().lines().toList(),
            value -> this.challengeLevel.setRewardText(String.join("\n", value)),
            Constants.CONVERSATIONS + "write-reward-text", Constants.CONVERSATIONS + "reward-text-changed"));

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));

        if (!this.challengeLevel.getRewardText().isEmpty())
        {
            description.add(this.user.getTranslation(Constants.SHIFT_CLICK_TO_RESET));
        }
    }


    /**
     * Fills the REWARD_ITEMS button.
     */
    private void fillRewardItemsButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        if (this.challengeLevel.getRewardItems().isEmpty())
        {
            description.add(this.user.getTranslation(reference + "none"));
        }
        else
        {
            description.add(this.user.getTranslation(reference + "title"));

            Utils.groupEqualItems(this.challengeLevel.getRewardItems(), this.challengeLevel.getIgnoreRewardMetaData()).
                stream().
                sorted(Comparator.comparing(ItemStack::getType)).
                forEach(itemStack ->
                    description.add(this.user.getTranslationOrNothing(reference + "list",
                        "[number]", String.valueOf(itemStack.getAmount()),
                        "[item]", Utils.prettifyObject(itemStack, this.user))));
        }

        builder.icon(new ItemStack(Material.CHEST));
        builder.clickHandler((panel, user, clickType, slot) -> {
            ItemSelector.open(this.user,
                this.challengeLevel.getRewardItems(),
                (status, value) -> {
                    if (Boolean.TRUE.equals(status))
                    {
                        this.challengeLevel.setRewardItems(value);
                    }

                    this.build();
                });

            return true;
        });

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
    }


    /**
     * Fills the REWARD_EXPERIENCE button.
     */
    private void fillRewardExperienceButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        description.add(this.user.getTranslation(reference + Constants.VALUE_KEY,
            Constants.PARAMETER_NUMBER, String.valueOf(this.challengeLevel.getRewardExperience())));
        builder.icon(new ItemStack(Material.EXPERIENCE_BOTTLE));
        builder.clickHandler(this.numberInput(
            number -> this.challengeLevel.setRewardExperience(number.intValue()),
            Constants.INPUT_NUMBER, 0, Integer.MAX_VALUE));

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
    }


    /**
     * Fills the REWARD_MONEY button.
     */
    private void fillRewardMoneyButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        description.add(this.user.getTranslation(reference + Constants.VALUE_KEY,
            Constants.PARAMETER_NUMBER, String.valueOf(this.challengeLevel.getRewardMoney())));
        builder.icon(new ItemStack(this.addon.isEconomyProvided() ? Material.GOLD_INGOT : Material.BARRIER));
        builder.clickHandler(this.numberInput(
            number -> this.challengeLevel.setRewardMoney(number.doubleValue()),
            Constants.INPUT_NUMBER, 0, Double.MAX_VALUE));

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
    }


    /**
     * Fills the REWARD_ISLAND_LEVEL button.
     */
    private void fillRewardIslandLevelButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        description.add(this.user.getTranslation(reference + Constants.VALUE_KEY,
            Constants.PARAMETER_NUMBER, String.valueOf(this.challengeLevel.getRewardIslandLevel())));
        builder.icon(new ItemStack(this.addon.isLevelProvided() ? Material.EXPERIENCE_BOTTLE : Material.BARRIER));
        builder.clickHandler(this.numberInput(
            number -> this.challengeLevel.setRewardIslandLevel(number.longValue()),
            Constants.INPUT_NUMBER, 0, Long.MAX_VALUE));

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
    }


    /**
     * Fills the REWARD_COMMANDS button.
     */
    private void fillRewardCommandsButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        builder.icon(new ItemStack(Material.COMMAND_BLOCK));

        description.add(this.user.getTranslation(reference + Constants.VALUE_KEY));
        description.addAll(this.challengeLevel.getRewardCommands());

        builder.clickHandler(this.listInput(this.challengeLevel::getRewardCommands, this.challengeLevel::setRewardCommands,
            Constants.CONVERSATIONS + "write-reward-commands", Constants.CONVERSATIONS + "reward-commands-changed"));

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));

        if (!this.challengeLevel.getRewardCommands().isEmpty())
        {
            description.add(this.user.getTranslation(Constants.SHIFT_CLICK_TO_RESET));
        }
    }


    /**
     * Fills the ADD_IGNORED_META button.
     */
    private void fillAddIgnoredMetaButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        if (this.challengeLevel.getIgnoreRewardMetaData().isEmpty())
        {
            description.add(this.user.getTranslation(reference + "none"));
        }
        else
        {
            description.add(this.user.getTranslation(reference + "title"));

            this.challengeLevel.getIgnoreRewardMetaData().stream().
                sorted(Comparator.comparing(Material::name)).
                forEach(itemStack ->
                    description.add(this.user.getTranslationOrNothing(reference + "list",
                        "[item]", Utils.prettifyObject(itemStack, this.user))));
        }

        builder.icon(new ItemStack(Material.GREEN_SHULKER_BOX));

        builder.clickHandler((panel, user, clickType, slot) -> {
            if (this.challengeLevel.getRewardItems().isEmpty())
            {
                // Do nothing if no requirements are set.
                return true;
            }

            // Allow choosing only from inventory items.
            Set<Material> collection = Arrays.stream(Material.values()).collect(Collectors.toSet());
            this.challengeLevel.getRewardItems().stream().
                map(ItemStack::getType).
                forEach(collection::remove);
            collection.addAll(this.challengeLevel.getIgnoreRewardMetaData());

            if (Material.values().length == collection.size())
            {
                // If all materials are blocked, then do not allow to open gui.
                return true;
            }

            MultiBlockSelector.open(this.user,
                UnifiedMultiSelector.Mode.ANY,
                collection,
                (status, materials) ->
                {
                    if (Boolean.TRUE.equals(status))
                    {
                        materials.addAll(this.challengeLevel.getIgnoreRewardMetaData());
                        this.challengeLevel.setIgnoreRewardMetaData(new HashSet<>(materials));
                    }

                    this.build();
                });
            return true;
        });

        description.add("");
        description.add(this.user.getTranslation(Constants.TIPS + "click-to-add"));
    }


    /**
     * Fills the REMOVE_IGNORED_META button.
     */
    private void fillRemoveIgnoredMetaButton(PanelItemBuilder builder, List<String> description)
    {
        builder.icon(new ItemStack(Material.RED_SHULKER_BOX));

        builder.clickHandler((panel, user, clickType, slot) -> {
            if (this.challengeLevel.getIgnoreRewardMetaData().isEmpty())
            {
                // Do nothing if no requirements are set.
                return true;
            }

            // Allow choosing only from inventory items.
            Set<Material> collection = Arrays.stream(Material.values()).collect(Collectors.toSet());
            collection.removeAll(this.challengeLevel.getIgnoreRewardMetaData());

            MultiBlockSelector.open(this.user,
                UnifiedMultiSelector.Mode.ANY,
                collection,
                (status, materials) ->
                {
                    if (Boolean.TRUE.equals(status))
                    {
                        this.challengeLevel.getIgnoreRewardMetaData().removeAll(materials);
                    }

                    this.build();
                });
            return true;
        });

        description.add("");
        description.add(this.user.getTranslation(Constants.TIPS + "click-to-remove"));
    }


    /**
     * Fills the NAME button.
     */
    private void fillNameButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        description.add(this.user.getTranslation(reference + Constants.VALUE_KEY,
            Constants.PARAMETER_NAME, this.challengeLevel.getFriendlyName()));

        builder.icon(new ItemStack(Material.NAME_TAG));

        builder.clickHandler((panel, user, clickType, i) ->
        {
            // Create consumer that process description change
            Consumer<String> consumer = value ->
            {
                if (value != null)
                {
                    this.challengeLevel.setFriendlyName(value);
                }

                this.build();
            };

            // start conversation
            ConversationUtils.createStringInput(consumer,
                user,
                user.getTranslation(Constants.CONVERSATIONS + "write-name"),
                user.getTranslation(Constants.CONVERSATIONS + "name-changed"),
                this.challengeLevel.getFriendlyName());

            return true;
        });

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
    }


    /**
     * Fills the DESCRIPTION button.
     */
    private void fillDescriptionButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        builder.icon(new ItemStack(Material.WRITTEN_BOOK));

        description.add(this.user.getTranslation(reference + Constants.VALUE_KEY));
        description.add(Util.translateColorCodes(this.challengeLevel.getUnlockMessage()));

        builder.clickHandler(this.listInput(
            () -> this.challengeLevel.getUnlockMessage().lines().toList(),
            value -> this.challengeLevel.setUnlockMessage(String.join("\n", value)),
            Constants.CONVERSATIONS + "write-description", Constants.CONVERSATIONS + "description-changed"));

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));

        if (!this.challengeLevel.getUnlockMessage().isEmpty())
        {
            description.add(this.user.getTranslation(Constants.SHIFT_CLICK_TO_RESET));
        }
    }


    /**
     * Fills the ICON, LOCKED_ICON button.
     */
    private void fillIconButton(PanelItemBuilder builder, List<String> description, Button button)
    {
        builder.icon(button == Button.LOCKED_ICON ?
            this.challengeLevel.getLockedIcon() :
            this.challengeLevel.getIcon());

        builder.clickHandler(this.changeAndRebuild(() -> this.selectedButton = button));

        if (this.selectedButton != button)
        {
            description.add("");
            description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
        }
        else
        {
            description.add("");
            description.add(this.user.getTranslation(Constants.TIPS + "click-on-item"));
        }

        builder.glow(this.selectedButton == button);
    }


    /**
     * Fills the ORDER button.
     */
    private void fillOrderButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        description.add(this.user.getTranslation(reference + Constants.VALUE_KEY,
            Constants.PARAMETER_NUMBER, String.valueOf(this.challengeLevel.getOrder())));

        builder.icon(new ItemStack(Material.HOPPER, Math.max(1, this.challengeLevel.getOrder())));
        builder.clickHandler(this.numberInput(
            number -> this.challengeLevel.setOrder(number.intValue()),
            Constants.INPUT_NUMBER, 0, 2000));

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
    }


    /**
     * Fills the WAIVER_AMOUNT button.
     */
    private void fillWaiverAmountButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        description.add(this.user.getTranslation(reference + Constants.VALUE_KEY,
                Constants.PARAMETER_NUMBER, String.valueOf(this.challengeLevel.getWaiverAmount())));

        builder.icon(new ItemStack(Material.HOPPER, Math.max(1, this.challengeLevel.getWaiverAmount())));
        builder.clickHandler(this.numberInput(
            number -> this.challengeLevel.setWaiverAmount(number.intValue()),
            Constants.INPUT_NUMBER, 0, 2000));

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
    }


    /**
     * Fills the ADD_CHALLENGES button.
     */
    private void fillAddChallengesButton(PanelItemBuilder builder, List<String> description)
    {
        builder.icon(new ItemStack(Material.WATER_BUCKET));
        builder.clickHandler((panel, user, clickType, slot) -> {
            ChallengesManager manager = this.addon.getChallengesManager();

            // Get all challenge that is not in current level.
            List<Challenge> challengeList = manager.getAllChallenges(this.world);
            challengeList.removeAll(manager.getLevelChallenges(this.challengeLevel, true));

            // Generate descriptions for these challenges
            Map<Challenge, List<String>> challengeDescriptionMap = challengeList.stream().
                collect(Collectors.toMap(challenge -> challenge,
                    challenge -> this.generateChallengeDescription(challenge, null),
                    (a, b) -> b,
                    () -> LinkedHashMap.newLinkedHashMap(challengeList.size())));

            // Open select gui
            ChallengeSelector.open(this.user,
                Material.BLUE_STAINED_GLASS_PANE,
                challengeDescriptionMap,
                (status, valueSet) -> {
                    if (Boolean.TRUE.equals(status))
                    {
                        valueSet.forEach(challenge ->
                            manager.addChallengeToLevel(challenge, this.challengeLevel));
                    }

                this.build();
            });

            return true;
        });

        description.add("");
        description.add(this.user.getTranslation(Constants.TIPS + "click-to-add"));
    }


    /**
     * Fills the REMOVE_CHALLENGES button.
     */
    private void fillRemoveChallengesButton(PanelItemBuilder builder, List<String> description)
    {
        builder.icon(new ItemStack(Material.LAVA_BUCKET));
        builder.clickHandler((panel, user, clickType, slot) -> {
            ChallengesManager manager = this.addon.getChallengesManager();

            // Get all challenge that is in current level.
            List<Challenge> challengeList = manager.getLevelChallenges(this.challengeLevel, true);

            // Generate descriptions for these challenges
            Map<Challenge, List<String>> challengeDescriptionMap = challengeList.stream().
                collect(Collectors.toMap(challenge -> challenge,
                    challenge -> this.generateChallengeDescription(challenge, null),
                    (a, b) -> b,
                    () -> LinkedHashMap.newLinkedHashMap(challengeList.size())));

            // Open select gui
            ChallengeSelector.open(this.user,
                Material.RED_STAINED_GLASS_PANE,
                challengeDescriptionMap,
                (status, valueSet) -> {
                    if (Boolean.TRUE.equals(status))
                    {
                        valueSet.forEach(challenge ->
                            manager.removeChallengeFromLevel(challenge, this.challengeLevel));
                    }

                this.build();
            });

            return true;
        });

        description.add("");
        description.add(this.user.getTranslation(Constants.TIPS + "click-to-remove"));
    }



    // ---------------------------------------------------------------------
    // Section: Classes
    // ---------------------------------------------------------------------


    /**
     * This class allows changing icon for Generator Tier
     */
    private class IconChanger implements PanelListener
    {
        /**
         * Process inventory click. If generator icon is selected and user clicks on item in his inventory, then change
         * icon to the item from inventory.
         *
         * @param user the user
         * @param event the event
         */
        @Override
        public void onInventoryClick(User user, InventoryClickEvent event)
        {
            // Handle icon changing
            if (EditLevelPanel.this.selectedButton != null &&
                event.getCurrentItem() != null &&
                !event.getCurrentItem().getType().equals(Material.AIR) &&
                event.getRawSlot() > 44)
            {
                // set material and amount only. Other data should be removed.

                if (EditLevelPanel.this.selectedButton == Button.ICON)
                {
                    EditLevelPanel.this.challengeLevel.setIcon(event.getCurrentItem().clone());
                    // Deselect icon
                    EditLevelPanel.this.selectedButton = null;
                    // Rebuild icon
                    EditLevelPanel.this.build();
                }
                else if (EditLevelPanel.this.selectedButton == Button.LOCKED_ICON)
                {
                    EditLevelPanel.this.challengeLevel.setLockedIcon(event.getCurrentItem().clone());
                    // Deselect icon
                    EditLevelPanel.this.selectedButton = null;
                    // Rebuild icon
                    EditLevelPanel.this.build();
                }
            }
        }


        /**
         * On inventory close.
         *
         * @param event the event
         */
        @Override
        public void onInventoryClose(InventoryCloseEvent event)
        {
            // Do nothing
        }


        /**
         * Setup current listener.
         */
        @Override
        public void setup()
        {
            // Do nothing
        }
    }


    // ---------------------------------------------------------------------
    // Section: Enums
    // ---------------------------------------------------------------------


    /**
     * Represents different buttons that could be in menus.
     */
    private enum Button
    {
        NAME,
        ICON,
        LOCKED_ICON,
        DESCRIPTION,
        ORDER,
        WAIVER_AMOUNT,

        REWARD_TEXT,
        REWARD_ITEMS,
        REWARD_EXPERIENCE,
        REWARD_MONEY,
        REWARD_ISLAND_LEVEL,
        REWARD_COMMANDS,

        ADD_IGNORED_META,
        REMOVE_IGNORED_META,

        ADD_CHALLENGES,
        REMOVE_CHALLENGES
    }


    /**
     * Represents different types of menus
     */
    private enum MenuType
    {
        PROPERTIES,
        CHALLENGES,
        REWARDS
    }


    // ---------------------------------------------------------------------
    // Section: Variables
    // ---------------------------------------------------------------------

    /**
     * This variable holds current challenge level that is in editing GUI.
     */
    private final ChallengeLevel challengeLevel;

    /**
     * Variable holds current active menu.
     */
    private MenuType currentMenuType;

    private Button selectedButton;
}