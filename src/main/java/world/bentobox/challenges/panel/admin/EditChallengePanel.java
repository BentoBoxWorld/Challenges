package world.bentobox.challenges.panel.admin;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.ItemStack;

import lv.id.bonne.panelutils.PanelUtils;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import world.bentobox.bentobox.api.panels.PanelItem;
import world.bentobox.bentobox.api.panels.PanelListener;
import world.bentobox.bentobox.api.panels.builders.PanelBuilder;
import world.bentobox.bentobox.api.panels.builders.PanelItemBuilder;
import world.bentobox.bentobox.api.user.User;
import world.bentobox.bentobox.util.Util;
import world.bentobox.challenges.ChallengesAddon;
import world.bentobox.challenges.database.object.Challenge;
import world.bentobox.challenges.database.object.requirements.InventoryRequirements;
import world.bentobox.challenges.database.object.requirements.IslandRequirements;
import world.bentobox.challenges.database.object.requirements.OtherRequirements;
import world.bentobox.challenges.database.object.requirements.StatisticRequirements;
import world.bentobox.challenges.panel.CommonPanel;
import world.bentobox.challenges.panel.ConversationUtils;
import world.bentobox.challenges.panel.util.EnvironmentSelector;
import world.bentobox.challenges.panel.util.ItemSelector;
import world.bentobox.challenges.panel.util.MultiBiomeSelector;
import world.bentobox.challenges.panel.util.MultiBlockSelector;
import world.bentobox.challenges.panel.util.UnifiedMultiSelector;
import world.bentobox.challenges.utils.Constants;
import world.bentobox.challenges.utils.Utils;

/**
 * This class contains all necessary methods that creates GUI and allow to edit
 * challenges properties.
 */
public class EditChallengePanel extends CommonPanel {
    // ---------------------------------------------------------------------
    // Section: Constructors
    // ---------------------------------------------------------------------

    /**
     * @param addon            Addon where panel operates.
     * @param world            World from which panel was created.
     * @param user             User who created panel.
     * @param topLabel         Command top label which creates panel (f.e. island or
     *                         ai)
     * @param permissionPrefix Command permission prefix (f.e. bskyblock.)
     * @param challenge        - challenge that needs editing
     */
    private EditChallengePanel(ChallengesAddon addon, User user, World world, String topLabel, String permissionPrefix,
            Challenge challenge) {
        super(addon, user, world, topLabel, permissionPrefix);
        this.challenge = challenge;
        this.currentMenuType = MenuType.PROPERTIES;
    }

    /**
     * @param panel     Parent panel
     * @param challenge challenge that needs editing.
     */
    private EditChallengePanel(CommonPanel panel, Challenge challenge) {
        super(panel);
        this.challenge = challenge;
        // Default panel should be Properties.
        this.currentMenuType = MenuType.PROPERTIES;
    }

    /**
     * Open the Challenges Edit GUI.
     *
     * @param addon            the addon
     * @param world            the world
     * @param user             the user
     * @param topLabel         the top label
     * @param permissionPrefix the permission prefix
     * @param challenge        - challenge that needs editing
     */
    public static void open(ChallengesAddon addon, User user, World world, String topLabel, String permissionPrefix,
            Challenge challenge) {
        new EditChallengePanel(addon, user, world, topLabel, permissionPrefix, challenge).build();
    }

    /**
     * Open the Challenges Edit GUI.
     *
     * @param panel     - Parent Panel
     * @param challenge - challenge that needs editing
     */
    public static void open(CommonPanel panel, Challenge challenge) {
        new EditChallengePanel(panel, challenge).build();
    }

    // ---------------------------------------------------------------------
    // Section: Panel Creation related methods
    // ---------------------------------------------------------------------

    /**
     * {@inheritDoc}
     */
    @Override
    protected void build() {
        PanelBuilder panelBuilder = new PanelBuilder().user(this.user).name(this.user
                .getTranslation(Constants.TITLE + "edit-challenge", "[challenge]", this.challenge.getFriendlyName()));

        PanelUtils.fillBorder(panelBuilder);

        panelBuilder.item(2, this.createMenuButton(MenuType.PROPERTIES));
        panelBuilder.item(4, this.createMenuButton(MenuType.REQUIREMENTS));
        panelBuilder.item(6, this.createMenuButton(MenuType.REWARDS));

        if (this.currentMenuType.equals(MenuType.PROPERTIES)) {
            this.buildMainPropertiesPanel(panelBuilder);
        } else if (this.currentMenuType.equals(MenuType.REQUIREMENTS)) {
            switch (this.challenge.getChallengeType()) {
            case INVENTORY_TYPE -> this.buildInventoryRequirementsPanel(panelBuilder);
            case ISLAND_TYPE -> this.buildIslandRequirementsPanel(panelBuilder);
            case OTHER_TYPE -> this.buildOtherRequirementsPanel(panelBuilder);
            case STATISTIC_TYPE -> this.buildStatisticRequirementsPanel(panelBuilder);
            }
        } else if (this.currentMenuType.equals(MenuType.REWARDS)) {
            this.buildRewardsPanel(panelBuilder);
        }

        panelBuilder.item(44, this.returnButton);

        // Every time when this GUI is build, save challenge
        // This will ensure that all main things will be always stored
        this.addon.getChallengesManager().saveChallenge(this.challenge);
        // If for some reason challenge is not loaded, do it.
        this.addon.getChallengesManager().loadChallenge(this.challenge, this.world, false, null, true);

        panelBuilder.build();
    }

    /**
     * This class populate ChallengesEditGUI with main challenge settings.
     * 
     * @param panelBuilder PanelBuilder where icons must be added.
     */
    private void buildMainPropertiesPanel(PanelBuilder panelBuilder) {
        panelBuilder.listener(new IconChanger());

        panelBuilder.item(10, this.createButton(Button.NAME));
        panelBuilder.item(13, this.createButton(Button.HIDE_REWARD_ITEMS));
        panelBuilder.item(16, this.createButton(Button.DEPLOYED));

        panelBuilder.item(19, this.createButton(Button.ICON));
        panelBuilder.item(22, this.createButton(Button.DESCRIPTION));
        panelBuilder.item(25, this.createButton(Button.ORDER));

        panelBuilder.item(28, this.createButton(Button.ENVIRONMENT));
        panelBuilder.item(31, this.createButton(Button.REMOVE_ON_COMPLETE));

        // Team challenge properties.
        panelBuilder.item(34, this.createButton(Button.TEAM_CHALLENGE));

        if (this.challenge.isTeamChallenge())
        {
            panelBuilder.item(37, this.createButton(Button.TEAM_PRESENCE));
            panelBuilder.item(39, this.createButton(Button.AGGREGATE_TEAM));
            panelBuilder.item(41, this.createButton(Button.PER_MEMBER));
            panelBuilder.item(43, this.createButton(Button.HIDE_IF_NO_TEAM));
        }
    }

    /**
     * This class populates ChallengesEditGUI with island challenges requirement
     * elements.
     * 
     * @param panelBuilder PanelBuilder where icons must be added.
     */
    private void buildIslandRequirementsPanel(PanelBuilder panelBuilder) {
        panelBuilder.item(19, this.createRequirementButton(RequirementButton.REQUIRED_ENTITIES));
        panelBuilder.item(20, this.createRequirementButton(RequirementButton.REQUIRED_ENTITYTAGS));
        panelBuilder.item(28, this.createRequirementButton(RequirementButton.REMOVE_ENTITIES));

        panelBuilder.item(21, this.createRequirementButton(RequirementButton.REQUIRED_BLOCKS));
        panelBuilder.item(22, this.createRequirementButton(RequirementButton.REQUIRED_MATERIALTAGS));
        panelBuilder.item(30, this.createRequirementButton(RequirementButton.REMOVE_BLOCKS));


        panelBuilder.item(23, this.createRequirementButton(RequirementButton.SEARCH_RADIUS));
        panelBuilder.item(24, this.createRequirementButton(RequirementButton.REQUIRED_BIOMES));
        panelBuilder.item(25, this.createRequirementButton(RequirementButton.REQUIRED_PERMISSIONS));
    }

    /**
     * This class populates ChallengesEditGUI with inventory challenges requirement
     * elements.
     * 
     * @param panelBuilder PanelBuilder where icons must be added.
     */
    private void buildInventoryRequirementsPanel(PanelBuilder panelBuilder) {
        panelBuilder.item(10, this.createRequirementButton(RequirementButton.REQUIRED_ITEMS));
        panelBuilder.item(19, this.createRequirementButton(RequirementButton.REMOVE_ITEMS));

        if (!this.challenge.<InventoryRequirements>getRequirements().getRequiredItems().isEmpty()) {
            panelBuilder.item(12, this.createRequirementButton(RequirementButton.ADD_IGNORED_META));

            if (!this.challenge.<InventoryRequirements>getRequirements().getIgnoreMetaData().isEmpty()) {
                panelBuilder.item(21, this.createRequirementButton(RequirementButton.REMOVE_IGNORED_META));
            }
        }

        panelBuilder.item(25, this.createRequirementButton(RequirementButton.REQUIRED_PERMISSIONS));
    }

    /**
     * This class populates ChallengesEditGUI with other challenges requirement
     * elements.
     * 
     * @param panelBuilder PanelBuilder where icons must be added.
     */
    private void buildOtherRequirementsPanel(PanelBuilder panelBuilder) {
        panelBuilder.item(10, this.createRequirementButton(RequirementButton.REQUIRED_EXPERIENCE));
        panelBuilder.item(19, this.createRequirementButton(RequirementButton.REMOVE_EXPERIENCE));

        panelBuilder.item(12, this.createRequirementButton(RequirementButton.REQUIRED_MONEY));
        panelBuilder.item(21, this.createRequirementButton(RequirementButton.REMOVE_MONEY));

        panelBuilder.item(14, this.createRequirementButton(RequirementButton.REQUIRED_PAPI));
        panelBuilder.item(23, this.createRequirementButton(RequirementButton.REQUIRED_LEVEL));

        panelBuilder.item(16, this.createRequirementButton(RequirementButton.REQUIRED_ADVANCEMENTS));

        panelBuilder.item(25, this.createRequirementButton(RequirementButton.REQUIRED_PERMISSIONS));
    }

    /**
     * This class populates ChallengesEditGUI with other challenges requirement
     * elements.
     * 
     * @param panelBuilder PanelBuilder where icons must be added.
     */
    private void buildStatisticRequirementsPanel(PanelBuilder panelBuilder) {
        // Give user the ability to add or remove statistics
        panelBuilder.item(10, this.createRequirementButton(RequirementButton.REQUIRED_STATISTICS));
    }

    /**
     * This class populates ChallengesEditGUI with challenges reward elements.
     * 
     * @param panelBuilder PanelBuilder where icons must be added.
     */
    private void buildRewardsPanel(PanelBuilder panelBuilder) {
        panelBuilder.item(10, this.createRewardButton(RewardButton.REWARD_TEXT));
        panelBuilder.item(19, this.createRewardButton(RewardButton.REWARD_COMMANDS));

        panelBuilder.item(11, this.createRewardButton(RewardButton.REWARD_ITEMS));
        panelBuilder.item(20, this.createRewardButton(RewardButton.REWARD_EXPERIENCE));
        panelBuilder.item(29, this.createRewardButton(RewardButton.REWARD_MONEY));
        panelBuilder.item(37, this.createRewardButton(RewardButton.REWARD_CHANCE));
        panelBuilder.item(38, this.createRewardButton(RewardButton.REWARD_ISLAND_LEVEL));

        panelBuilder.item(22, this.createRewardButton(RewardButton.REPEATABLE));

        if (!this.challenge.getRewardItems().isEmpty() || !this.challenge.getRepeatItemReward().isEmpty()) {
            panelBuilder.item(31, this.createRewardButton(RewardButton.ADD_IGNORED_META));
        }

        if (!this.challenge.getIgnoreRewardMetaData().isEmpty()) {
            panelBuilder.item(32, this.createRewardButton(RewardButton.REMOVE_IGNORED_META));
        }

        if (this.challenge.isRepeatable()) {
            panelBuilder.item(13, this.createRewardButton(RewardButton.COOL_DOWN));
            panelBuilder.item(23, this.createRewardButton(RewardButton.REPEAT_COUNT));

            panelBuilder.item(15, this.createRewardButton(RewardButton.REPEAT_REWARD_TEXT));
            panelBuilder.item(24, this.createRewardButton(RewardButton.REPEAT_REWARD_COMMANDS));

            panelBuilder.item(16, this.createRewardButton(RewardButton.REPEAT_REWARD_ITEMS));
            panelBuilder.item(25, this.createRewardButton(RewardButton.REPEAT_REWARD_EXPERIENCE));
            panelBuilder.item(34, this.createRewardButton(RewardButton.REPEAT_REWARD_MONEY));
            panelBuilder.item(43, this.createRewardButton(RewardButton.REPEAT_REWARD_ISLAND_LEVEL));
        }
    }

    // ---------------------------------------------------------------------
    // Section: Other methods
    // ---------------------------------------------------------------------

    /**
     * This method creates top menu buttons, that allows to switch "tabs".
     * 
     * @param menuType Menu Type which button must be constructed.
     * @return PanelItem that represents given menu type.
     */
    private PanelItem createMenuButton(MenuType menuType) {
        final String reference = Constants.BUTTON + menuType.name().toLowerCase() + ".";

        final String name = this.user.getTranslation(reference + "name");
        final List<String> description = new ArrayList<>(3);
        description.add(this.user.getTranslation(reference + Constants.DESCRIPTION_KEY));
        description.add("");
        description.add(this.user.getTranslation(Constants.TIPS + "click-to-select"));

        ItemStack icon;
        boolean glow;
        PanelItem.ClickHandler clickHandler;

        switch (menuType) {
        case PROPERTIES -> {
            icon = new ItemStack(Material.CRAFTING_TABLE);
            clickHandler = (panel, user, clickType, slot) -> {
                this.currentMenuType = MenuType.PROPERTIES;
                this.build();

                return true;
            };
            glow = this.currentMenuType.equals(MenuType.PROPERTIES);
        }
        case REQUIREMENTS -> {
            icon = new ItemStack(Material.HOPPER);
            clickHandler = (panel, user, clickType, slot) -> {
                this.currentMenuType = MenuType.REQUIREMENTS;
                this.build();

                return true;
            };
            glow = this.currentMenuType.equals(MenuType.REQUIREMENTS);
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
        return new PanelItemBuilder().icon(icon).name(name).description(description).glow(glow)
                .clickHandler(clickHandler).build();
    }

    /**
     * This method creates buttons for default main menu.
     * 
     * @param button Button which panel item must be created.
     * @return PanelItem that represents given button.
     */
    private PanelItem createButton(Button button) {
        final String reference = Constants.BUTTON + button.name().toLowerCase() + ".";

        final String name = this.user.getTranslation(reference + "name");
        final List<String> description = new ArrayList<>(3);
        description.add(this.user.getTranslation(reference + Constants.DESCRIPTION_KEY));

        PanelItemBuilder builder = new PanelItemBuilder().name(name);

        switch (button)
        {
            case NAME -> this.fillNameButton(builder, description, reference);
            case HIDE_REWARD_ITEMS -> this.fillHideRewardItemsButton(builder, description, reference);
            case DEPLOYED -> this.fillDeployedButton(builder, description, reference);
            case ICON -> this.fillIconButton(builder, description, button);
            case DESCRIPTION -> this.fillDescriptionButton(builder, description, reference);
            case ORDER -> this.fillOrderButton(builder, description, reference);
            case ENVIRONMENT -> this.fillEnvironmentButton(builder, description, reference);
            case REMOVE_ON_COMPLETE -> this.fillRemoveOnCompleteButton(builder, description, reference);
            case TEAM_CHALLENGE -> this.fillToggle(builder, description, reference,
                Material.PLAYER_HEAD,
                this.challenge::isTeamChallenge, this.challenge::setTeamChallenge);
            case TEAM_PRESENCE -> this.fillTeamPresenceButton(builder, description, reference);
            case AGGREGATE_TEAM -> this.fillAggregateTeamButton(builder, description, reference);
            case PER_MEMBER -> this.fillPerMemberButton(builder, description, reference);
            case HIDE_IF_NO_TEAM -> this.fillToggle(builder, description, reference,
                Material.BARRIER,
                this.challenge::isHideIfNoTeam, this.challenge::setHideIfNoTeam);
            default -> builder.icon(new ItemStack(Material.PAPER));
        }

        return builder.description(description).build();
    }


    /**
     * Fills the NAME button.
     */
    private void fillNameButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        description.add(this.user.getTranslation(reference + Constants.VALUE_KEY, Constants.PARAMETER_NAME,
                this.challenge.getFriendlyName()));

        builder.icon(new ItemStack(Material.NAME_TAG));

        builder.clickHandler((panel, user, clickType, i) -> {
            // Create consumer that process description change
            Consumer<String> consumer = value -> {
                if (value != null) {
                    this.challenge.setFriendlyName(value);
                }

                this.build();
            };

            // start conversation
            ConversationUtils.createStringInput(consumer, user,
                    user.getTranslation(Constants.CONVERSATIONS + "write-name"),
                    user.getTranslation(Constants.CONVERSATIONS + "name-changed"),
                    this.challenge.getFriendlyName());

            return true;
        });

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
    }


    /**
     * Fills the HIDE_REWARD_ITEMS button.
     */
    private void fillHideRewardItemsButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        description.add(this.user
                .getTranslation(reference + (this.challenge.isHideRewardItems() ? "hide" : "show")));

        builder.icon(new ItemStack(Material.LEVER));
        builder.clickHandler((panel, user, clickType, slot) -> {
            if (this.challenge.isValid()) {
                this.challenge.setHideRewardItems(!challenge.isHideRewardItems()); // Toggle
            } else {
                Utils.sendMessage(this.user, this.world, Constants.CONVERSATIONS + "invalid-challenge",
                        Constants.PARAMETER_CHALLENGE, this.challenge.getFriendlyName());
                this.challenge.setDeployed(false);
            }

            this.build();
            return true;
        });
        builder.glow(this.challenge.isHideRewardItems());

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_TOGGLE));
    }


    /**
     * Fills the DEPLOYED button.
     */
    private void fillDeployedButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        description
                .add(this.user.getTranslation(reference + (this.challenge.isDeployed() ? Constants.ENABLED_KEY : Constants.DISABLED_KEY)));

        builder.icon(new ItemStack(Material.LEVER));
        builder.clickHandler((panel, user, clickType, slot) -> {
            if (this.challenge.isValid()) {
                this.challenge.setDeployed(!this.challenge.isDeployed());
            } else {
                Utils.sendMessage(this.user, this.world, Constants.CONVERSATIONS + "invalid-challenge",
                        Constants.PARAMETER_CHALLENGE, this.challenge.getFriendlyName());
                this.challenge.setDeployed(false);
            }

            this.build();
            return true;
        });
        builder.glow(this.challenge.isDeployed());

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_TOGGLE));
    }


    /**
     * Fills the ICON button.
     */
    private void fillIconButton(PanelItemBuilder builder, List<String> description, Button button)
    {
        builder.icon(this.challenge.getIcon());
        builder.clickHandler(this.changeAndRebuild(() -> this.selectedButton = button));
        builder.glow(this.selectedButton == button);

        if (this.selectedButton != button) {
            description.add("");
            description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
        } else {
            description.add("");
            description.add(this.user.getTranslation(Constants.TIPS + "click-on-item"));
        }
    }


    /**
     * Fills the DESCRIPTION button.
     */
    private void fillDescriptionButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        builder.icon(new ItemStack(Material.WRITTEN_BOOK));

        description.add(this.user.getTranslation(reference + Constants.VALUE_KEY));
        this.challenge.getDescription().forEach(line -> description.add(Util.translateColorCodes(line)));

        builder.clickHandler(this.listInput(this.challenge::getDescription, this.challenge::setDescription,
                Constants.CONVERSATIONS + "write-description", Constants.CONVERSATIONS + "description-changed"));

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));

        if (!this.challenge.getDescription().isEmpty()) {
            description.add(this.user.getTranslation(Constants.SHIFT_CLICK_TO_RESET));
        }
    }


    /**
     * Fills the ORDER button.
     */
    private void fillOrderButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        description.add(this.user.getTranslation(reference + Constants.VALUE_KEY, Constants.PARAMETER_NUMBER,
                String.valueOf(this.challenge.getOrder())));

        builder.icon(new ItemStack(Material.HOPPER, Math.max(1, this.challenge.getOrder())));
        builder.clickHandler(this.numberInput(
            number -> this.challenge.setOrder(number.intValue()),
            Constants.INPUT_NUMBER, 0, 2000));

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
    }


    /**
     * Fills the ENVIRONMENT button.
     */
    private void fillEnvironmentButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        description.add(this.user.getTranslation(
                this.challenge.getEnvironment().contains(World.Environment.NORMAL) ? reference + Constants.ENABLED_KEY
                        : reference + Constants.DISABLED_KEY)
                + Utils.prettifyObject(World.Environment.NORMAL, this.user));
        description.add(this.user.getTranslation(
                this.challenge.getEnvironment().contains(World.Environment.NETHER) ? reference + Constants.ENABLED_KEY
                        : reference + Constants.DISABLED_KEY)
                + Utils.prettifyObject(World.Environment.NETHER, this.user));
        description.add(this.user.getTranslation(
                this.challenge.getEnvironment().contains(World.Environment.THE_END) ? reference + Constants.ENABLED_KEY
                        : reference + Constants.DISABLED_KEY)
                + Utils.prettifyObject(World.Environment.THE_END, this.user));

        builder.icon(new ItemStack(Material.DROPPER));
        builder.clickHandler((panel, user, clickType, slot) -> {
            EnvironmentSelector.open(this.user, this.challenge.getEnvironment(), (status, value) -> {
                if (Boolean.TRUE.equals(status)) {
                    this.challenge.setEnvironment(value);
                }

                this.build();
            });

            return true;
        });
    }


    /**
     * Fills the REMOVE_ON_COMPLETE button.
     */
    private void fillRemoveOnCompleteButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        description.add(this.user
                .getTranslation(reference + (this.challenge.isRemoveWhenCompleted() ? Constants.ENABLED_KEY : Constants.DISABLED_KEY)));

        if (this.challenge.isRemoveWhenCompleted()) {
            builder.icon(new ItemStack(Material.LAVA_BUCKET));
        } else {
            builder.icon(new ItemStack(Material.BUCKET));
        }

        builder.clickHandler(this.changeAndRebuild(
            () -> this.challenge.setRemoveWhenCompleted(!this.challenge.isRemoveWhenCompleted())));
        builder.glow(this.challenge.isRemoveWhenCompleted());

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_TOGGLE));
    }


    /**
     * Fills the TEAM_PRESENCE button.
     */
    private void fillTeamPresenceButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        int percent = (int) Math.round(this.challenge.getTeamPresence() * 100);
        description.add(this.user.getTranslation(reference + Constants.VALUE_KEY,
                Constants.PARAMETER_NUMBER, String.valueOf(percent)));

        builder.icon(new ItemStack(Material.COMPASS));
        builder.clickHandler(this.numberInput(
            number -> this.challenge.setTeamPresence(Math.clamp(number.intValue(), 0, 100) / 100.0),
            Constants.INPUT_NUMBER, 0, 100));

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
    }


    /**
     * Fills the AGGREGATE_TEAM button.
     */
    private void fillAggregateTeamButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        description.add(this.user.getTranslation(reference +
                (this.challenge.isAggregateTeam() ? Constants.ENABLED_KEY : Constants.DISABLED_KEY)));

        builder.icon(new ItemStack(Material.CHEST));
        builder.clickHandler((panel, user, clickType, slot) -> {
            this.challenge.setAggregateTeam(!this.challenge.isAggregateTeam());

            if (this.challenge.isAggregateTeam()) {
                // Aggregate and per-member are mutually exclusive.
                this.challenge.setPerMember(false);
            }

            this.build();
            return true;
        });
        builder.glow(this.challenge.isAggregateTeam());

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_TOGGLE));
    }


    /**
     * Fills the PER_MEMBER button.
     */
    private void fillPerMemberButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        description.add(this.user.getTranslation(reference +
                (this.challenge.isPerMember() ? Constants.ENABLED_KEY : Constants.DISABLED_KEY)));

        builder.icon(new ItemStack(Material.PLAYER_HEAD));
        builder.clickHandler((panel, user, clickType, slot) -> {
            this.challenge.setPerMember(!this.challenge.isPerMember());

            if (this.challenge.isPerMember()) {
                // Aggregate and per-member are mutually exclusive.
                this.challenge.setAggregateTeam(false);
            }

            this.build();
            return true;
        });
        builder.glow(this.challenge.isPerMember());

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_TOGGLE));
    }


    /**
     * This method creates buttons for requirements menu.
     * 
     * @param button Button which panel item must be created.
     * @return PanelItem that represents given button.
     */
    private PanelItem createRequirementButton(RequirementButton button) {
        switch (button) {
        case REQUIRED_PERMISSIONS -> {
            String reference = Constants.BUTTON + button.name().toLowerCase() + ".";

            String name = this.user.getTranslation(reference + "name");
            final List<String> description = new ArrayList<>(3);
            description.add(this.user.getTranslation(reference + Constants.DESCRIPTION_KEY));

            if (this.challenge.getRequirements().getRequiredPermissions().isEmpty()) {
                description.add(this.user.getTranslation(reference + "none"));
            } else {
                description.add(this.user.getTranslation(reference + Constants.TITLE_KEY));

                this.challenge.getRequirements().getRequiredPermissions().forEach(permission -> description
                        .add(this.user.getTranslation(reference + "permission", "[permission]", permission)));
            }

            ItemStack icon = new ItemStack(Material.REDSTONE_LAMP);

            PanelItem.ClickHandler clickHandler = (panel, user, clickType, i) -> {
                // Create consumer that process description change
                Consumer<List<String>> consumer = value -> {
                    if (value != null) {
                        this.challenge.getRequirements().setRequiredPermissions(new HashSet<>(value));
                    }

                    this.build();
                };

                if (!this.challenge.getRequirements().getRequiredPermissions().isEmpty() && clickType.isShiftClick()) {
                    // Reset to the empty value
                    consumer.accept(Collections.emptyList());
                } else {
                    // start conversation
                    ConversationUtils.createStringListInput(consumer, user,
                            user.getTranslation(Constants.CONVERSATIONS + "write-permissions"),
                            user.getTranslation(Constants.CONVERSATIONS + "permissions-changed"),
                            this.challenge.getRequirements().getRequiredPermissions().stream().sorted().toList());
                }

                return true;
            };

            description.add("");
            description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));

            if (!this.challenge.getRequirements().getRequiredPermissions().isEmpty()) {
                description.add(this.user.getTranslation(Constants.SHIFT_CLICK_TO_RESET));
            }
            return new PanelItemBuilder().icon(icon).name(name).description(description).clickHandler(clickHandler)
                    .build();
        }
        // Buttons for Island Requirements
        case REQUIRED_ENTITIES, REMOVE_ENTITIES, REQUIRED_BLOCKS, REMOVE_BLOCKS, SEARCH_RADIUS,
                REQUIRED_MATERIALTAGS, REQUIRED_ENTITYTAGS -> {
            return this.createIslandRequirementButton(button);
        }
        // Biome requirement is a self-contained island requirement, kept out of the large
        // createIslandRequirementButton switch.
        case REQUIRED_BIOMES -> {
            return this.createBiomeRequirementButton();
        }
        // Buttons for Inventory Requirements
        case REQUIRED_ITEMS, REMOVE_ITEMS, ADD_IGNORED_META, REMOVE_IGNORED_META -> {
            return this.createInventoryRequirementButton(button);
        }
        // Buttons for Other Requirements
        case REQUIRED_EXPERIENCE, REMOVE_EXPERIENCE, REQUIRED_LEVEL, REQUIRED_MONEY, REMOVE_MONEY, REQUIRED_PAPI,
                REQUIRED_ADVANCEMENTS -> {
            return this.createOtherRequirementButton(button);
        }
        // Statistics
        case REQUIRED_STATISTICS -> {
            return this.createStatisticsRequirementButton(button);
        }
        // Default behaviour.
        default -> {
            return PanelItem.empty();
        }
        }
    }

    /**
     * This method creates buttons for island requirements menu.
     * 
     * @param button Button which panel item must be created.
     * @return PanelItem that represents given button.
     */
    private PanelItem createIslandRequirementButton(RequirementButton button) {
        final String reference = Constants.BUTTON + button.name().toLowerCase() + ".";

        final String name = this.user.getTranslation(reference + "name");
        final List<String> description = new ArrayList<>(3);
        description.add(this.user.getTranslation(reference + Constants.DESCRIPTION_KEY));

        PanelItemBuilder builder = new PanelItemBuilder().name(name);

        final IslandRequirements requirements = this.challenge.getRequirements();

        switch (button)
        {
            case REQUIRED_ENTITIES -> this.fillIslandRequiredEntitiesButton(builder, description, reference, requirements);
            case REMOVE_ENTITIES -> this.fillToggle(builder, description, reference,
                Material.LEVER,
                requirements::isRemoveEntities, requirements::setRemoveEntities);
            case REQUIRED_MATERIALTAGS -> this.fillIslandRequiredMaterialtagsButton(builder, description, reference, requirements);
            case REQUIRED_ENTITYTAGS -> this.fillIslandRequiredEntitytagsButton(builder, description, reference, requirements);
            case REQUIRED_BLOCKS -> this.fillIslandRequiredBlocksButton(builder, description, reference, requirements);
            case REMOVE_BLOCKS -> this.fillToggle(builder, description, reference,
                Material.LEVER,
                requirements::isRemoveBlocks, requirements::setRemoveBlocks);
            case SEARCH_RADIUS -> this.fillIslandSearchRadiusButton(builder, description, reference, requirements);
            default -> builder.icon(new ItemStack(Material.PAPER));
        }
        return builder.description(description).build();
    }


    /**
     * Fills the REQUIRED_ENTITIES button.
     */
    private void fillIslandRequiredEntitiesButton(PanelItemBuilder builder, List<String> description, String reference, IslandRequirements requirements)
    {
        if (requirements.getRequiredEntities().isEmpty()) {
            description.add(this.user.getTranslation(reference + "none"));
        } else {
            description.add(this.user.getTranslation(reference + Constants.TITLE_KEY));

            requirements.getRequiredEntities().forEach(
                    (entity, count) -> description.add(this.user.getTranslation(reference + "list", "[entity]",
                            Utils.prettifyObject(entity, this.user), Constants.PARAMETER_NUMBER, String.valueOf(count))));
        }

        builder.icon(new ItemStack(Material.CREEPER_HEAD));
        builder.clickHandler((panel, user, clickType, slot) -> {
            ManageEntitiesPanel.open(this, requirements.getRequiredEntities());
            return true;
        });

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
    }


    /**
     * Fills the REQUIRED_MATERIALTAGS button.
     */
    private void fillIslandRequiredMaterialtagsButton(PanelItemBuilder builder, List<String> description, String reference, IslandRequirements requirements)
    {
        if (requirements.getRequiredMaterialTags().isEmpty()) {
            description.add(this.user.getTranslation(reference + "none"));
        } else {
            description.add(this.user.getTranslation(reference + Constants.TITLE_KEY));
            // Add Material Tags only
            requirements.getRequiredMaterialTags()
                    .forEach((block, count) -> description.add(this.user.getTranslation(reference + "list", "[tag]",
                            Utils.prettifyObject(block, this.user), Constants.PARAMETER_NUMBER, String.valueOf(count))));
        }

        builder.icon(new ItemStack(Material.STONE_BRICKS));
        builder.clickHandler((panel, user, clickType, slot) -> {
            ManageBlockGroupsPanel.open(this, requirements.getRequiredMaterialTags());
            return true;
        });

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
    }


    /**
     * Fills the REQUIRED_ENTITYTAGS button.
     */
    private void fillIslandRequiredEntitytagsButton(PanelItemBuilder builder, List<String> description, String reference, IslandRequirements requirements)
    {
        if (requirements.getRequiredEntityTypeTags().isEmpty()) {
            description.add(this.user.getTranslation(reference + "none"));
        } else {
            description.add(this.user.getTranslation(reference + Constants.TITLE_KEY));
            // Add Material Tags only
            requirements.getRequiredEntityTypeTags()
                    .forEach((block, count) -> description.add(this.user.getTranslation(reference + "list", "[tag]",
                            Utils.prettifyObject(block, this.user), Constants.PARAMETER_NUMBER, String.valueOf(count))));
        }

        builder.icon(new ItemStack(Material.ZOMBIE_HEAD));
        builder.clickHandler((panel, user, clickType, slot) -> {
            ManageEntityGroupsPanel.open(this, requirements.getRequiredEntityTypeTags());
            return true;
        });

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
    }


    /**
     * Fills the REQUIRED_BLOCKS button.
     */
    private void fillIslandRequiredBlocksButton(PanelItemBuilder builder, List<String> description, String reference, IslandRequirements requirements)
    {
        if (requirements.getRequiredBlocks().isEmpty()) {
            description.add(this.user.getTranslation(reference + "none"));
        } else {
            description.add(this.user.getTranslation(reference + Constants.TITLE_KEY));
            requirements.getRequiredBlocks()
                    .forEach((block, count) -> description.add(this.user.getTranslation(reference + "list",
                            "[block]", Utils.prettifyObject(block, this.user), Constants.PARAMETER_NUMBER, String.valueOf(count))));
        }

        builder.icon(new ItemStack(Material.STONE));
        builder.clickHandler((panel, user, clickType, slot) -> {
            ManageBlocksPanel.open(this, requirements.getRequiredBlocks());
            return true;
        });

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
    }


    /**
     * Fills the SEARCH_RADIUS button.
     */
    private void fillIslandSearchRadiusButton(PanelItemBuilder builder, List<String> description, String reference, IslandRequirements requirements)
    {
        description.add(this.user.getTranslation(reference + Constants.VALUE_KEY, Constants.PARAMETER_NUMBER,
                String.valueOf(requirements.getSearchRadius())));
        builder.icon(new ItemStack(Material.COBBLESTONE_WALL));
        builder.clickHandler((panel, user, clickType, i) -> {
            Consumer<Number> numberConsumer = number -> {
                if (number != null) {
                    requirements.setSearchRadius(number.intValue());
                }

                // reopen panel
                this.build();
            };

            int maxSearchDistance = this.addon.getPlugin().getIWM().getAddon(this.world)
                    .map(gameModeAddon -> gameModeAddon.getWorldSettings().getIslandDistance()).orElse(100);

            ConversationUtils.createNumericInput(numberConsumer, this.user,
                    this.user.getTranslation(Constants.INPUT_NUMBER), 1, maxSearchDistance);

            return true;
        });

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
    }



    /**
     * Creates the "Required Biomes" button for island challenges. Left-click opens the biome
     * selector (hiding already-chosen biomes); right-click clears the list.
     *
     * @return the PanelItem for the biome requirement button.
     */
    private PanelItem createBiomeRequirementButton() {
        final String reference = Constants.BUTTON + RequirementButton.REQUIRED_BIOMES.name().toLowerCase() + ".";
        final String name = this.user.getTranslation(reference + "name");
        final IslandRequirements requirements = this.challenge.getRequirements();
        final List<String> description = new ArrayList<>();
        description.add(this.user.getTranslation(reference + Constants.DESCRIPTION_KEY));

        if (requirements.getRequiredBiomes().isEmpty()) {
            description.add(this.user.getTranslation(reference + "none"));
        } else {
            description.add(this.user.getTranslation(reference + Constants.TITLE_KEY));
            // Sort so the biome list renders in a stable order (the underlying set is unordered).
            requirements.getRequiredBiomes().stream()
                    .sorted(Comparator.comparing(Utils::prettifyBiome))
                    .forEach(biomeKey -> description.add(
                            this.user.getTranslation(reference + "list", "[biome]", Utils.prettifyBiome(biomeKey))));
        }

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_ADD));

        if (!requirements.getRequiredBiomes().isEmpty()) {
            description.add(this.user.getTranslation(Constants.TIPS + "right-click-to-clear"));
        }

        return new PanelItemBuilder().icon(new ItemStack(Material.GRASS_BLOCK)).name(name).description(description)
                .glow(false).clickHandler((panel, user, clickType, slot) -> {
                    if (clickType.isRightClick()) {
                        requirements.getRequiredBiomes().clear();
                        this.build();
                    } else {
                        this.openBiomeSelector(requirements);
                    }
                    return true;
                }).build();
    }


    /**
     * Opens the biome selector for the given island requirements, excluding already-chosen
     * biomes, and adds the chosen biomes back to the requirement before rebuilding the panel.
     *
     * @param requirements the island requirements being edited.
     */
    private void openBiomeSelector(IslandRequirements requirements) {
        Set<Biome> excluded = requirements.getRequiredBiomes().stream()
                .map(key -> Registry.BIOME.get(NamespacedKey.fromString(key)))
                .filter(Objects::nonNull).collect(Collectors.toSet());

        MultiBiomeSelector.open(this.user, excluded, (status, biomes) -> {
            if (Boolean.TRUE.equals(status) && biomes != null) {
                biomes.forEach(biome -> requirements.getRequiredBiomes().add(MultiBiomeSelector.biomeKey(biome)));
            }

            this.build();
        });
    }

    /**
     * This method creates buttons for inventory requirements menu.
     * 
     * @param button Button which panel item must be created.
     * @return PanelItem that represents given button.
     */
    private PanelItem createStatisticsRequirementButton(RequirementButton button) {
        final String reference = Constants.BUTTON + button.name().toLowerCase() + ".";

        final String name = this.user.getTranslation(reference + "name");
        final List<String> description = new ArrayList<>(3);
        description.add(this.user.getTranslation(reference + Constants.DESCRIPTION_KEY));

        ItemStack icon;
        boolean glow;
        PanelItem.ClickHandler clickHandler;

        final StatisticRequirements requirements = this.challenge.getRequirements();
        // Just one special statistic button right now
        if (button == RequirementButton.REQUIRED_STATISTICS) {
            if (requirements.getRequiredStatistics().isEmpty()) {
                description.add(this.user.getTranslation(reference + "none"));
            } else {
                description.add(this.user.getTranslation(reference + Constants.TITLE_KEY));

                requirements.getRequiredStatistics().stream()
                        .sorted(Comparator.comparing(r -> r.statistic().getKey().getKey()))
                        // Just list the name of the statistic
                        .forEach(sr -> description.add(this.user.getTranslationOrNothing(reference + "list", "[name]",
                                Utils.prettifyObject(sr.statistic(), user))));
            }

            icon = new ItemStack(Material.CHEST);
            clickHandler = (panel, user, clickType, slot) -> {
                // Deal with adding and removing statistics in the MultiStatisticSelector class
                ManageStatisticsPanel.open(this, requirements.getRequiredStatistics());
                return true;
            };
            glow = false;
        } else {// This should never need to be shown. Just for future expansion.
            glow = false;
            icon = new ItemStack(Material.PAPER);
            clickHandler = null;
        }

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
        return new PanelItemBuilder().icon(icon).name(name).description(description).glow(glow)
                .clickHandler(clickHandler).build();
    }

    /**
     * This method creates buttons for inventory requirements menu.
     * 
     * @param button Button which panel item must be created.
     * @return PanelItem that represents given button.
     */
    private PanelItem createInventoryRequirementButton(RequirementButton button) {
        final String reference = Constants.BUTTON + button.name().toLowerCase() + ".";

        final String name = this.user.getTranslation(reference + "name");
        final List<String> description = new ArrayList<>(3);
        description.add(this.user.getTranslation(reference + Constants.DESCRIPTION_KEY));

        PanelItemBuilder builder = new PanelItemBuilder().name(name);

        final InventoryRequirements requirements = this.challenge.getRequirements();

        switch (button)
        {
            case REQUIRED_ITEMS -> this.fillInventoryRequiredItemsButton(builder, description, reference, requirements);
            case REMOVE_ITEMS -> this.fillToggle(builder, description, reference,
                Material.LEVER,
                requirements::isTakeItems, requirements::setTakeItems);
            case ADD_IGNORED_META -> this.fillInventoryAddIgnoredMetaButton(builder, description, reference, requirements);
            case REMOVE_IGNORED_META -> this.fillInventoryRemoveIgnoredMetaButton(builder, description, requirements);
            default -> builder.icon(new ItemStack(Material.PAPER));
        }
        return builder.description(description).build();
    }


    /**
     * Fills the REQUIRED_ITEMS button.
     */
    private void fillInventoryRequiredItemsButton(PanelItemBuilder builder, List<String> description, String reference, InventoryRequirements requirements)
    {
        if (requirements.getRequiredItems().isEmpty()) {
            description.add(this.user.getTranslation(reference + "none"));
        } else {
            description.add(this.user.getTranslation(reference + Constants.TITLE_KEY));

            Utils.groupEqualItems(requirements.getRequiredItems(), requirements.getIgnoreMetaData()).stream()
                    .sorted(Comparator.comparing(ItemStack::getType))
                    .forEach(itemStack -> description.add(this.user.getTranslationOrNothing(reference + "list",
                            Constants.PARAMETER_NUMBER, String.valueOf(itemStack.getAmount()), Constants.PARAMETER_ITEM,
                            Utils.prettifyObject(itemStack, this.user))));
        }

        builder.icon(new ItemStack(Material.CHEST));
        builder.clickHandler((panel, user, clickType, slot) -> {
            ItemSelector.open(this.user, requirements.getRequiredItems(), (status, value) -> {
                if (Boolean.TRUE.equals(status)) {
                    requirements.setRequiredItems(value);
                }

                this.build();
            });
            return true;
        });

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
    }


    /**
     * Fills the ADD_IGNORED_META button.
     */
    private void fillInventoryAddIgnoredMetaButton(PanelItemBuilder builder, List<String> description, String reference, InventoryRequirements requirements)
    {
        if (requirements.getIgnoreMetaData().isEmpty()) {
            description.add(this.user.getTranslation(reference + "none"));
        } else {
            description.add(this.user.getTranslation(reference + Constants.TITLE_KEY));

            requirements.getIgnoreMetaData().stream().sorted(Comparator.comparing(Material::name))
                    .forEach(itemStack -> description.add(this.user.getTranslationOrNothing(reference + "list",
                            Constants.PARAMETER_ITEM, Utils.prettifyObject(itemStack, this.user))));
        }

        builder.icon(new ItemStack(Material.GREEN_SHULKER_BOX));

        builder.clickHandler((panel, user, clickType, slot) -> {
            if (requirements.getRequiredItems().isEmpty()) {
                // Do nothing if no requirements are set.
                return true;
            }

            // Allow choosing only from inventory items.
            Set<Material> collection = Arrays.stream(Material.values()).collect(Collectors.toSet());
            requirements.getRequiredItems().stream().map(ItemStack::getType).forEach(collection::remove);
            collection.addAll(requirements.getIgnoreMetaData());

            if (Material.values().length == collection.size()) {
                // If there are no items anymore, then do not allow opening gui.
                return true;
            }

            MultiBlockSelector.open(this.user, UnifiedMultiSelector.Mode.ANY, collection, (status, materials) -> {
                if (Boolean.TRUE.equals(status)) {
                    materials.addAll(requirements.getIgnoreMetaData());
                    requirements.setIgnoreMetaData(new HashSet<>(materials));
                }

                this.build();
            });
            return true;
        });

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_ADD));
    }


    /**
     * Fills the REMOVE_IGNORED_META button.
     */
    private void fillInventoryRemoveIgnoredMetaButton(PanelItemBuilder builder, List<String> description, InventoryRequirements requirements)
    {
        builder.icon(new ItemStack(Material.RED_SHULKER_BOX));

        builder.clickHandler((panel, user, clickType, slot) -> {
            if (requirements.getIgnoreMetaData().isEmpty()) {
                // Do nothing if no requirements are set.
                return true;
            }

            // Allow choosing only from inventory items.
            Set<Material> collection = Arrays.stream(Material.values()).collect(Collectors.toSet());
            collection.removeAll(requirements.getIgnoreMetaData());

            MultiBlockSelector.open(this.user, UnifiedMultiSelector.Mode.ANY, collection, (status, materials) -> {
                if (Boolean.TRUE.equals(status)) {
                    requirements.getIgnoreMetaData().removeAll(materials);
                }

                this.build();
            });
            return true;
        });

        description.add("");
        description.add(this.user.getTranslation(Constants.TIPS + "click-to-remove"));
    }


    /**
     * This method creates buttons for other requirements menu.
     * 
     * @param button Button which panel item must be created.
     * @return PanelItem that represents given button.
     */
    private PanelItem createOtherRequirementButton(RequirementButton button) {
        final String reference = Constants.BUTTON + button.name().toLowerCase() + ".";

        final String name = this.user.getTranslation(reference + "name");
        final List<String> description = new ArrayList<>(3);
        description.add(this.user.getTranslation(reference + Constants.DESCRIPTION_KEY));

        PanelItemBuilder builder = new PanelItemBuilder().name(name);

        final OtherRequirements requirements = this.challenge.getRequirements();

        switch (button)
        {
            case REQUIRED_EXPERIENCE -> this.fillOtherRequiredExperienceButton(builder, description, reference, requirements);
            case REMOVE_EXPERIENCE -> this.fillToggle(builder, description, reference,
                Material.LEVER,
                requirements::isTakeExperience, requirements::setTakeExperience);
            case REQUIRED_LEVEL -> this.fillOtherRequiredLevelButton(builder, description, reference, requirements);
            case REQUIRED_PAPI -> this.fillOtherRequiredPapiButton(builder, description, reference, requirements);
            case REQUIRED_ADVANCEMENTS -> this.fillOtherRequiredAdvancementsButton(builder, description, reference, requirements);
            case REQUIRED_MONEY -> this.fillOtherRequiredMoneyButton(builder, description, reference, requirements);
            case REMOVE_MONEY -> this.fillToggle(builder, description, reference,
                this.addon.isEconomyProvided() ? Material.LEVER : Material.BARRIER,
                requirements::isTakeMoney, requirements::setTakeMoney);
            default -> builder.icon(new ItemStack(Material.PAPER));
        }
        return builder.description(description).build();
    }


    /**
     * Fills the REQUIRED_EXPERIENCE button.
     */
    private void fillOtherRequiredExperienceButton(PanelItemBuilder builder, List<String> description, String reference, OtherRequirements requirements)
    {
        description.add(this.user.getTranslation(reference + Constants.VALUE_KEY, Constants.PARAMETER_NUMBER,
                String.valueOf(requirements.getRequiredExperience())));
        builder.icon(new ItemStack(Material.EXPERIENCE_BOTTLE));
        builder.clickHandler(this.numberInput(
            number -> requirements.setRequiredExperience(number.intValue()),
            Constants.INPUT_NUMBER, 0, Integer.MAX_VALUE));

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
    }


    /**
     * Fills the REQUIRED_LEVEL button.
     */
    private void fillOtherRequiredLevelButton(PanelItemBuilder builder, List<String> description, String reference, OtherRequirements requirements)
    {
        description.add(this.user.getTranslation(reference + Constants.VALUE_KEY, Constants.PARAMETER_NUMBER,
                String.valueOf(requirements.getRequiredIslandLevel())));
        builder.icon(new ItemStack(this.addon.isLevelProvided() ? Material.BEACON : Material.BARRIER));
        builder.clickHandler(this.numberInput(
            number -> requirements.setRequiredIslandLevel(number.longValue()),
            Constants.INPUT_NUMBER, 0, Integer.MAX_VALUE));

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
    }


    /**
     * Fills the REQUIRED_PAPI button.
     */
    private void fillOtherRequiredPapiButton(PanelItemBuilder builder, List<String> description, String reference, OtherRequirements requirements)
    {
        if (!requirements.getPapiString().isEmpty()) {
            description
                    .add(this.user.getTranslation(reference + Constants.VALUE_KEY, "[formula]", requirements.getPapiString()));
        }
        builder.icon(new ItemStack(
                this.addon.getPlugin().getHooks().getHook("PlaceholderAPI").isPresent() ? Material.PAPER
                        : Material.BARRIER));
        builder.clickHandler((panel, user, clickType, i) -> {
            Consumer<String> stringConsumer = string -> {
                if (string != null) {
                    requirements.setPapiString(string);
                }

                // reopen panel
                this.build();
            };
            ConversationUtils.createStringInput(stringConsumer, user,
                    this.user.getTranslation(Constants.CONVERSATIONS + "enter-formula"), "",
                    requirements.getPapiString());

            return true;
        });

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
    }


    /**
     * Fills the REQUIRED_ADVANCEMENTS button.
     */
    private void fillOtherRequiredAdvancementsButton(PanelItemBuilder builder, List<String> description, String reference, OtherRequirements requirements)
    {
        requirements.getAdvancements().forEach(adv -> description
                .add(this.user.getTranslation(reference + "list", "[name]", PlainTextComponentSerializer.plainText().serialize(adv.getDisplay().title()))));

        builder.icon(new ItemStack(Material.CYAN_BANNER));
        builder.clickHandler((panel, user, clickType, i) -> {
            // Deal with adding and removing statistics in the ManageAdvancementsPanel class
            ManageAdvancementsPanel.open(this, requirements.getAdvancements());

            return true;
        });

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
    }


    /**
     * Fills the REQUIRED_MONEY button.
     */
    private void fillOtherRequiredMoneyButton(PanelItemBuilder builder, List<String> description, String reference, OtherRequirements requirements)
    {
        description.add(this.user.getTranslation(reference + Constants.VALUE_KEY, Constants.PARAMETER_NUMBER,
                String.valueOf(requirements.getRequiredMoney())));
        builder.icon(new ItemStack(this.addon.isEconomyProvided() ? Material.GOLD_INGOT : Material.BARRIER));
        builder.clickHandler(this.numberInput(
            number -> requirements.setRequiredMoney(number.doubleValue()),
            Constants.INPUT_NUMBER, 0, Double.MAX_VALUE));

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
    }


    /**
     * This method creates buttons for rewards menu.
     * 
     * @param button Button which panel item must be created.
     * @return PanelItem that represents given button.
     */
    private PanelItem createRewardButton(RewardButton button) {
        final String reference = Constants.BUTTON + button.name().toLowerCase() + ".";

        final String name = this.user.getTranslation(reference + "name");
        final List<String> description = new ArrayList<>(3);
        description.add(this.user.getTranslation(reference + Constants.DESCRIPTION_KEY));

        PanelItemBuilder builder = new PanelItemBuilder().name(name);

        switch (button)
        {
            case REWARD_TEXT -> this.fillRewardRewardTextButton(builder, description, reference);
            case REWARD_ITEMS -> this.fillRewardRewardItemsButton(builder, description, reference);
            case REWARD_EXPERIENCE -> this.fillRewardRewardExperienceButton(builder, description, reference);
            case REWARD_MONEY -> this.fillRewardRewardMoneyButton(builder, description, reference);
            case REWARD_CHANCE -> this.fillRewardRewardChanceButton(builder, description, reference);
            case REWARD_ISLAND_LEVEL -> this.fillRewardRewardIslandLevelButton(builder, description, reference);
            case REWARD_COMMANDS -> this.fillRewardRewardCommandsButton(builder, description, reference);
            case REPEATABLE -> this.fillToggle(builder, description, reference,
                Material.LEVER,
                this.challenge::isRepeatable, this.challenge::setRepeatable);
            case REPEAT_COUNT -> this.fillRewardRepeatCountButton(builder, description, reference);
            case COOL_DOWN -> this.fillRewardCoolDownButton(builder, description, reference);
            case REPEAT_REWARD_TEXT -> this.fillRewardRepeatRewardTextButton(builder, description, reference);
            case REPEAT_REWARD_ITEMS -> this.fillRewardRepeatRewardItemsButton(builder, description, reference);
            case REPEAT_REWARD_EXPERIENCE -> this.fillRewardRepeatRewardExperienceButton(builder, description, reference);
            case REPEAT_REWARD_MONEY -> this.fillRewardRepeatRewardMoneyButton(builder, description, reference);
            case REPEAT_REWARD_ISLAND_LEVEL -> this.fillRewardRepeatRewardIslandLevelButton(builder, description, reference);
            case REPEAT_REWARD_COMMANDS -> this.fillRewardRepeatRewardCommandsButton(builder, description, reference);
            case ADD_IGNORED_META -> this.fillRewardAddIgnoredMetaButton(builder, description, reference);
            case REMOVE_IGNORED_META -> this.fillRewardRemoveIgnoredMetaButton(builder, description);
            default -> builder.icon(new ItemStack(Material.PAPER));
        }
        return builder.description(description).build();
    }


    /**
     * Fills the REWARD_TEXT button.
     */
    private void fillRewardRewardTextButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        builder.icon(new ItemStack(Material.WRITTEN_BOOK));

        description.add(this.user.getTranslation(reference + Constants.VALUE_KEY));
        description.add(Util.translateColorCodes(this.challenge.getRewardText()));

        builder.clickHandler(this.listInput(
            () -> this.challenge.getRewardText().lines().toList(),
            value -> this.challenge.setRewardText(String.join("\n", value)),
                Constants.CONVERSATIONS + "write-reward-text", Constants.CONVERSATIONS + "reward-text-changed"));

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));

        if (!this.challenge.getRewardText().isEmpty()) {
            description.add(this.user.getTranslation(Constants.SHIFT_CLICK_TO_RESET));
        }
    }


    /**
     * Fills the REWARD_ITEMS button.
     */
    private void fillRewardRewardItemsButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        if (this.challenge.getRewardItems().isEmpty()) {
            description.add(this.user.getTranslation(reference + "none"));
        } else {
            description.add(this.user.getTranslation(reference + Constants.TITLE_KEY));

            Utils.groupEqualItems(this.challenge.getRewardItems(), this.challenge.getIgnoreRewardMetaData())
                    .stream().sorted(Comparator.comparing(ItemStack::getType))
                    .forEach(itemStack -> description.add(this.user.getTranslationOrNothing(reference + "list",
                            Constants.PARAMETER_NUMBER, String.valueOf(itemStack.getAmount()), Constants.PARAMETER_ITEM,
                            Utils.prettifyObject(itemStack, this.user))));
        }

        builder.icon(new ItemStack(Material.CHEST));
        builder.clickHandler((panel, user, clickType, slot) -> {
            ItemSelector.open(this.user, this.challenge.getRewardItems(), (status, value) -> {
                if (Boolean.TRUE.equals(status)) {
                    this.challenge.setRewardItems(value);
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
    private void fillRewardRewardExperienceButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        description.add(this.user.getTranslation(reference + Constants.VALUE_KEY, Constants.PARAMETER_NUMBER,
                String.valueOf(this.challenge.getRewardExperience())));
        builder.icon(new ItemStack(Material.EXPERIENCE_BOTTLE));
        builder.clickHandler(this.numberInput(
            number -> this.challenge.setRewardExperience(number.intValue()),
            Constants.INPUT_NUMBER, 0, Integer.MAX_VALUE));

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
    }


    /**
     * Fills the REWARD_MONEY button.
     */
    private void fillRewardRewardMoneyButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        description.add(this.user.getTranslation(reference + Constants.VALUE_KEY, Constants.PARAMETER_NUMBER,
                addon.getPlugin().getVault().map(v -> v.format(challenge.getRewardMoney()))
                        .orElse(String.valueOf(challenge.getRewardMoney()))));
        builder.icon(new ItemStack(this.addon.isEconomyProvided() ? Material.GOLD_INGOT : Material.BARRIER));
        builder.clickHandler(this.numberInput(
            number -> this.challenge.setRewardMoney(number.doubleValue()),
            Constants.INPUT_NUMBER, 0, Double.MAX_VALUE));

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
    }


    /**
     * Fills the REWARD_CHANCE button.
     */
    private void fillRewardRewardChanceButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        description.add(this.user.getTranslation(reference + Constants.VALUE_KEY, Constants.PARAMETER_NUMBER,
                String.valueOf(challenge.getRewardChance())));
        builder.icon(new ItemStack(Material.DIAMOND));
        builder.clickHandler(this.numberInput(
            number -> this.challenge.setRewardChance(number.intValue()),
            Constants.INPUT_NUMBER, 1, 100));

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
    }


    /**
     * Fills the REWARD_ISLAND_LEVEL button.
     */
    private void fillRewardRewardIslandLevelButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        description.add(this.user.getTranslation(reference + Constants.VALUE_KEY, Constants.PARAMETER_NUMBER,
                String.valueOf(this.challenge.getRewardIslandLevel())));
        builder.icon(new ItemStack(this.addon.isLevelProvided() ? Material.EXPERIENCE_BOTTLE : Material.BARRIER));
        builder.clickHandler(this.numberInput(
            number -> this.challenge.setRewardIslandLevel(number.longValue()),
            Constants.INPUT_NUMBER, 0, Long.MAX_VALUE));

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
    }


    /**
     * Fills the REWARD_COMMANDS button.
     */
    private void fillRewardRewardCommandsButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        builder.icon(new ItemStack(Material.COMMAND_BLOCK));

        description.add(this.user.getTranslation(reference + Constants.VALUE_KEY));
        description.addAll(this.challenge.getRewardCommands());

        builder.clickHandler(this.listInput(this.challenge::getRewardCommands, this.challenge::setRewardCommands,
                Constants.CONVERSATIONS + "write-reward-commands", Constants.CONVERSATIONS + "reward-commands-changed"));

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));

        if (!this.challenge.getRewardCommands().isEmpty()) {
            description.add(this.user.getTranslation(Constants.SHIFT_CLICK_TO_RESET));
        }
    }


    /**
     * Fills the REPEAT_COUNT button.
     */
    private void fillRewardRepeatCountButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        String valueKey = this.challenge.getMaxTimes() > 0 ? Constants.VALUE_KEY : "value-infinite";
        description.add(this.user.getTranslation(reference + valueKey, Constants.PARAMETER_NUMBER,
                String.valueOf(this.challenge.getMaxTimes())));
        builder.icon(new ItemStack(Material.COBBLESTONE_WALL));
        builder.clickHandler(this.numberInput(
            number -> this.challenge.setMaxTimes(number.intValue()),
            Constants.CONVERSATIONS + "input-repeat-count", 0, Integer.MAX_VALUE));

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
    }


    /**
     * Fills the COOL_DOWN button.
     */
    private void fillRewardCoolDownButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        description.add(this.user.getTranslation(reference + Constants.VALUE_KEY, "[time]",
                Utils.parseDuration(Duration.ofMillis(this.challenge.getTimeout()), this.user)));
        builder.icon(new ItemStack(Material.CLOCK));
        builder.clickHandler(this.numberInput(
            number -> this.challenge.setTimeout(number.longValue() * 1000),
            Constants.CONVERSATIONS + "input-seconds", 0, Integer.MAX_VALUE));

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
    }


    /**
     * Fills the REPEAT_REWARD_TEXT button.
     */
    private void fillRewardRepeatRewardTextButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        builder.icon(new ItemStack(Material.WRITTEN_BOOK));

        description.add(this.user.getTranslation(reference + Constants.VALUE_KEY));
        description.add(Util.translateColorCodes(this.challenge.getRepeatRewardText()));

        builder.clickHandler(this.listInput(
            () -> this.challenge.getRepeatRewardText().lines().toList(),
            value -> this.challenge.setRepeatRewardText(String.join("\n", value)),
                Constants.CONVERSATIONS + "write-repeat-reward-text", Constants.CONVERSATIONS + "repeat-reward-text-changed"));

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));

        if (!this.challenge.getRepeatRewardText().isEmpty()) {
            description.add(this.user.getTranslation(Constants.SHIFT_CLICK_TO_RESET));
        }
    }


    /**
     * Fills the REPEAT_REWARD_ITEMS button.
     */
    private void fillRewardRepeatRewardItemsButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        if (this.challenge.getRepeatItemReward().isEmpty()) {
            description.add(this.user.getTranslation(reference + "none"));
        } else {
            description.add(this.user.getTranslation(reference + Constants.TITLE_KEY));

            Utils.groupEqualItems(this.challenge.getRepeatItemReward(), this.challenge.getIgnoreRewardMetaData())
                    .stream().sorted(Comparator.comparing(ItemStack::getType))
                    .forEach(itemStack -> description.add(this.user.getTranslationOrNothing(reference + "list",
                            Constants.PARAMETER_NUMBER, String.valueOf(itemStack.getAmount()), Constants.PARAMETER_ITEM,
                            Utils.prettifyObject(itemStack, this.user))));
        }

        builder.icon(new ItemStack(Material.CHEST));
        builder.clickHandler((panel, user, clickType, slot) -> {
            ItemSelector.open(this.user, this.challenge.getRepeatItemReward(), (status, value) -> {
                if (Boolean.TRUE.equals(status)) {
                    this.challenge.setRepeatItemReward(value);
                }

                this.build();
            });

            return true;
        });

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
    }


    /**
     * Fills the REPEAT_REWARD_EXPERIENCE button.
     */
    private void fillRewardRepeatRewardExperienceButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        description.add(this.user.getTranslation(reference + Constants.VALUE_KEY, Constants.PARAMETER_NUMBER,
                String.valueOf(this.challenge.getRepeatExperienceReward())));
        builder.icon(new ItemStack(Material.EXPERIENCE_BOTTLE));
        builder.clickHandler(this.numberInput(
            number -> this.challenge.setRepeatExperienceReward(number.intValue()),
            Constants.INPUT_NUMBER, 0, Integer.MAX_VALUE));

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
    }


    /**
     * Fills the REPEAT_REWARD_MONEY button.
     */
    private void fillRewardRepeatRewardMoneyButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        description.add(this.user.getTranslation(reference + Constants.VALUE_KEY, Constants.PARAMETER_NUMBER,
                String.valueOf(this.challenge.getRepeatMoneyReward())));
        builder.icon(new ItemStack(this.addon.isEconomyProvided() ? Material.GOLD_NUGGET : Material.BARRIER));
        builder.clickHandler(this.numberInput(
            number -> this.challenge.setRepeatMoneyReward(number.doubleValue()),
            Constants.INPUT_NUMBER, 0, Double.MAX_VALUE));

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
    }


    /**
     * Fills the REPEAT_REWARD_ISLAND_LEVEL button.
     */
    private void fillRewardRepeatRewardIslandLevelButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        description.add(this.user.getTranslation(reference + Constants.VALUE_KEY, Constants.PARAMETER_NUMBER,
                String.valueOf(this.challenge.getRepeatIslandLevel())));
        builder.icon(new ItemStack(this.addon.isLevelProvided() ? Material.EXPERIENCE_BOTTLE : Material.BARRIER));
        builder.clickHandler(this.numberInput(
            number -> this.challenge.setRepeatIslandLevel(number.longValue()),
            Constants.INPUT_NUMBER, 0, Long.MAX_VALUE));

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));
    }


    /**
     * Fills the REPEAT_REWARD_COMMANDS button.
     */
    private void fillRewardRepeatRewardCommandsButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        builder.icon(new ItemStack(Material.COMMAND_BLOCK));

        description.add(this.user.getTranslation(reference + Constants.VALUE_KEY));
        description.addAll(this.challenge.getRepeatRewardCommands());

        builder.clickHandler(this.listInput(this.challenge::getRepeatRewardCommands, this.challenge::setRepeatRewardCommands,
                Constants.CONVERSATIONS + "write-repeat-reward-commands", Constants.CONVERSATIONS + "repeat-reward-commands-changed"));

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_CHANGE));

        if (!this.challenge.getRepeatRewardCommands().isEmpty()) {
            description.add(this.user.getTranslation(Constants.SHIFT_CLICK_TO_RESET));
        }
    }


    /**
     * Fills the ADD_IGNORED_META button.
     */
    private void fillRewardAddIgnoredMetaButton(PanelItemBuilder builder, List<String> description, String reference)
    {
        if (this.challenge.getIgnoreRewardMetaData().isEmpty()) {
            description.add(this.user.getTranslation(reference + "none"));
        } else {
            description.add(this.user.getTranslation(reference + Constants.TITLE_KEY));

            this.challenge.getIgnoreRewardMetaData().stream().sorted(Comparator.comparing(Material::name))
                    .forEach(itemStack -> description.add(this.user.getTranslationOrNothing(reference + "list",
                            Constants.PARAMETER_ITEM, Utils.prettifyObject(itemStack, this.user))));
        }

        builder.icon(new ItemStack(Material.GREEN_SHULKER_BOX));

        builder.clickHandler((panel, user, clickType, slot) -> {
            if (this.challenge.getRewardItems().isEmpty() && this.challenge.getRepeatItemReward().isEmpty()) {
                // Do nothing if no requirements are set.
                return true;
            }

            // Allow choosing only from inventory items.
            Set<Material> collection = Arrays.stream(Material.values()).collect(Collectors.toSet());
            this.challenge.getRewardItems().stream().map(ItemStack::getType).forEach(collection::remove);
            this.challenge.getRepeatItemReward().stream().map(ItemStack::getType).forEach(collection::remove);
            collection.addAll(this.challenge.getIgnoreRewardMetaData());

            if (Material.values().length == collection.size()) {
                // If there are no items anymore, then do not allow opening gui.
                return true;
            }

            MultiBlockSelector.open(this.user, UnifiedMultiSelector.Mode.ANY, collection, (status, materials) -> {
                if (Boolean.TRUE.equals(status)) {
                    materials.addAll(this.challenge.getIgnoreRewardMetaData());
                    this.challenge.setIgnoreRewardMetaData(new HashSet<>(materials));
                }

                this.build();
            });
            return true;
        });

        description.add("");
        description.add(this.user.getTranslation(Constants.CLICK_TO_ADD));
    }


    /**
     * Fills the REMOVE_IGNORED_META button.
     */
    private void fillRewardRemoveIgnoredMetaButton(PanelItemBuilder builder, List<String> description)
    {
        builder.icon(new ItemStack(Material.RED_SHULKER_BOX));

        builder.clickHandler((panel, user, clickType, slot) -> {
            if (this.challenge.getIgnoreRewardMetaData().isEmpty()) {
                // Do nothing if no requirements are set.
                return true;
            }

            // Allow choosing only from inventory items.
            Set<Material> collection = Arrays.stream(Material.values()).collect(Collectors.toSet());
            collection.removeAll(this.challenge.getIgnoreRewardMetaData());

            MultiBlockSelector.open(this.user, UnifiedMultiSelector.Mode.ANY, collection, (status, materials) -> {
                if (Boolean.TRUE.equals(status)) {
                    this.challenge.getIgnoreRewardMetaData().removeAll(materials);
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
    private class IconChanger implements PanelListener {
        /**
         * Process inventory click. If generator icon is selected and user clicks on
         * item in his inventory, then change icon to the item from inventory.
         *
         * @param user  the user
         * @param event the event
         */
        @Override
        public void onInventoryClick(User user, InventoryClickEvent event) {
            // Handle icon changing
            if (EditChallengePanel.this.selectedButton == Button.ICON && event.getCurrentItem() != null
                    && !event.getCurrentItem().getType().equals(Material.AIR) && event.getRawSlot() > 44) {
                // set material and amount only. Other data should be removed.
                EditChallengePanel.this.challenge.setIcon(event.getCurrentItem().clone());
                // Deselect icon
                EditChallengePanel.this.selectedButton = null;
                // Rebuild icon
                EditChallengePanel.this.build();
            }
        }

        /**
         * On inventory close.
         *
         * @param event the event
         */
        @Override
        public void onInventoryClose(InventoryCloseEvent event) {
            // Do nothing
        }

        /**
         * Setup current listener.
         */
        @Override
        public void setup() {
            // Do nothing
        }
    }

    // ---------------------------------------------------------------------
    // Section: Enums
    // ---------------------------------------------------------------------

    /**
     * Represents different types of menus
     */
    private enum MenuType {
        PROPERTIES, REQUIREMENTS, REWARDS
    }

    /**
     * Represents different buttons that could be in menus.
     */
    private enum Button {
        NAME, DEPLOYED, ICON, DESCRIPTION, ORDER, ENVIRONMENT, REMOVE_ON_COMPLETE, HIDE_REWARD_ITEMS,
        TEAM_CHALLENGE, TEAM_PRESENCE, AGGREGATE_TEAM, PER_MEMBER, HIDE_IF_NO_TEAM,
    }

    /**
     * Represents different rewards buttons that are used in menus.
     */
    private enum RewardButton {
        REWARD_TEXT, REWARD_ITEMS, REWARD_EXPERIENCE, REWARD_MONEY, REWARD_CHANCE, REWARD_ISLAND_LEVEL, REWARD_COMMANDS,

        REPEATABLE, REPEAT_COUNT, COOL_DOWN,

        REPEAT_REWARD_TEXT, REPEAT_REWARD_ITEMS, REPEAT_REWARD_EXPERIENCE, REPEAT_REWARD_MONEY, REPEAT_REWARD_ISLAND_LEVEL, REPEAT_REWARD_COMMANDS,

        ADD_IGNORED_META, REMOVE_IGNORED_META,
    }

    /**
     * Represents different requirement buttons that are used in menus.
     */
    public enum RequirementButton {
        REQUIRED_ENTITIES, REMOVE_ENTITIES, REQUIRED_BLOCKS, REMOVE_BLOCKS, SEARCH_RADIUS, REQUIRED_PERMISSIONS,
        REQUIRED_ITEMS, REMOVE_ITEMS, ADD_IGNORED_META, REMOVE_IGNORED_META, REQUIRED_EXPERIENCE, REMOVE_EXPERIENCE,
        REQUIRED_LEVEL, REQUIRED_MONEY, REMOVE_MONEY, STATISTIC, STATISTIC_BLOCKS, STATISTIC_ITEMS,
        STATISTIC_ENTITIES,
        STATISTIC_AMOUNT, REMOVE_STATISTIC, REQUIRED_MATERIALTAGS, REQUIRED_ENTITYTAGS, REQUIRED_STATISTICS,
        REMOVE_STATISTICS, REQUIRED_PAPI, REQUIRED_ADVANCEMENTS, REQUIRED_BIOMES,
    }

    // ---------------------------------------------------------------------
    // Section: Variables
    // ---------------------------------------------------------------------

    /**
     * Variable holds challenge thats needs editing.
     */
    private final Challenge challenge;

    private Button selectedButton;

    /**
     * Variable holds current active menu.
     */
    private MenuType currentMenuType;

}
