package world.bentobox.challenges.panel.admin;


import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import lv.id.bonne.panelutils.PanelUtils;
import world.bentobox.bentobox.api.panels.Panel;
import world.bentobox.bentobox.api.panels.PanelItem;
import world.bentobox.bentobox.api.panels.PanelListener;
import world.bentobox.bentobox.api.panels.builders.PanelBuilder;
import world.bentobox.bentobox.api.panels.builders.PanelItemBuilder;
import world.bentobox.bentobox.api.user.User;
import world.bentobox.challenges.ChallengesAddon;
import world.bentobox.challenges.panel.CommonPanel;
import world.bentobox.challenges.panel.ConversationUtils;
import world.bentobox.challenges.panel.util.ChallengeTypeSelector;
import world.bentobox.challenges.utils.Constants;
import world.bentobox.challenges.utils.Utils;
import world.bentobox.challenges.web.WebManager;


/**
 * This class contains Main
 */
public class AdminPanel extends CommonPanel
{
    // ---------------------------------------------------------------------
    // Section: Constructor
    // ---------------------------------------------------------------------

    /**
     * @param addon Addon where panel operates.
     * @param world World from which panel was created.
     * @param user User who created panel.
     * @param topLabel Command top label which creates panel (f.e. island or ai)
     * @param permissionPrefix Command permission prefix (f.e. bskyblock.)
     */
    private AdminPanel(ChallengesAddon addon,
        World world,
        User user,
        String topLabel,
        String permissionPrefix)
    {
        super(addon, user, world, topLabel, permissionPrefix);
    }


    /**
     * Open the Challenges Admin GUI.
     *
     * @param addon the addon
     * @param world the world
     * @param user the user
     * @param topLabel the top label
     * @param permissionPrefix the permission prefix
     */
    public static void open(ChallengesAddon addon,
        World world,
        User user,
        String topLabel,
        String permissionPrefix)
    {
        new AdminPanel(addon, world, user, topLabel, permissionPrefix).build();
    }


    // ---------------------------------------------------------------------
    // Section: Methods
    // ---------------------------------------------------------------------


    /**
     * {@inheritDoc}
     */
    @Override
    protected void build()
    {
        // Cancel any leftover refresh task from a previous build.
        if (this.libraryRefreshTask != null)
        {
            this.libraryRefreshTask.cancel();
            this.libraryRefreshTask = null;
        }

        PanelBuilder panelBuilder = new PanelBuilder().user(this.user).name(
            this.user.getTranslation(Constants.TITLE + "admin-gui"));

        PanelUtils.fillBorder(panelBuilder);

        panelBuilder.item(10, this.createButton(Button.COMPLETE_USER_CHALLENGES));
        panelBuilder.item(19, this.createButton(Button.RESET_USER_CHALLENGES));

        // Add All Player Data removal.
        panelBuilder.item(28, this.createButton(Button.USER_WIPE));

        // Add Challenges
        panelBuilder.item(12, this.createButton(Button.ADD_CHALLENGE));
        panelBuilder.item(13, this.createButton(Button.ADD_LEVEL));

        // Edit Challenges
        panelBuilder.item(21, this.createButton(Button.EDIT_CHALLENGE));
        panelBuilder.item(22, this.createButton(Button.EDIT_LEVEL));

        // Remove Challenges
        panelBuilder.item(30, this.createButton(Button.DELETE_CHALLENGE));
        panelBuilder.item(31, this.createButton(Button.DELETE_LEVEL));

        // Import Challenges
        panelBuilder.item(14, this.createButton(Button.IMPORT_TEMPLATE));
        panelBuilder.item(15, this.createButton(Button.IMPORT_DATABASE));
        panelBuilder.item(LIBRARY_SLOT, this.createButton(Button.LIBRARY));
        // Export Challenges
        panelBuilder.item(24, this.createButton(Button.EXPORT_CHALLENGES));

        // Edit Addon Settings
        panelBuilder.item(16, this.createButton(Button.EDIT_SETTINGS));

        // Button that deletes everything from challenges addon

		if (this.wipeAll)
		{
			panelBuilder.item(34, this.createButton(Button.COMPLETE_WIPE));
		}
		else
		{
			panelBuilder.item(34, this.createButton(Button.CHALLENGE_WIPE));
		}

        panelBuilder.item(44, this.returnButton);

        panelBuilder.listener(new RefreshCanceller());

        this.activePanel = panelBuilder.build();

        // If the library button is currently pending, poll for readiness and swap
        // the icon in place without reopening the inventory.
        if (WebManager.isEnabled() &&
            this.addon.getWebManager().getLibraryEntries().isEmpty())
        {
            this.scheduleLibraryRefresh();
        }
    }


    /**
     * Polls every second until the web library catalog has loaded, then swaps
     * slot 33 from the pending barrier to the ready cobweb without closing the
     * panel.
     */
    private void scheduleLibraryRefresh()
    {
        this.libraryRefreshTask = this.addon.getPlugin().getServer().getScheduler().
            runTaskTimer(this.addon.getPlugin(), () ->
            {
                if (this.activePanel == null)
                {
                    return;
                }
                if (this.addon.getWebManager().getLibraryEntries().isEmpty())
                {
                    return;
                }

                PanelItem ready = this.createButton(Button.LIBRARY);
                this.activePanel.getItems().put(LIBRARY_SLOT, ready);
                this.activePanel.getInventory().setItem(LIBRARY_SLOT, ready.getItem());

                if (this.libraryRefreshTask != null)
                {
                    this.libraryRefreshTask.cancel();
                    this.libraryRefreshTask = null;
                }
            }, 20L, 20L);
    }


    /**
     * This method is used to create PanelItem for each button type.
     * @param button Button which must be created.
     * @return PanelItem with necessary functionality.
     */
    private PanelItem createButton(Button button)
    {
        final String name = this.user.getTranslation(Constants.BUTTON + button.name().toLowerCase() + ".name");
        List<String> description = new ArrayList<>(3);
        description.add(this.user.getTranslation(Constants.BUTTON + button.name().toLowerCase() + ".description"));

        PanelItemBuilder builder = new PanelItemBuilder().name(name);


        switch (button)
        {
            case COMPLETE_USER_CHALLENGES -> this.fillCompleteUserChallengesButton(builder, description);
            case RESET_USER_CHALLENGES -> this.fillResetUserChallengesButton(builder, description);
            case ADD_CHALLENGE -> this.fillAddChallengeButton(builder, description);
            case ADD_LEVEL -> this.fillAddLevelButton(builder, description);
            case EDIT_CHALLENGE -> this.fillEditChallengeButton(builder, description);
            case EDIT_LEVEL -> this.fillEditLevelButton(builder, description);
            case DELETE_CHALLENGE -> this.fillDeleteChallengeButton(builder, description);
            case DELETE_LEVEL -> this.fillDeleteLevelButton(builder, description);
            case EDIT_SETTINGS -> this.fillEditSettingsButton(builder, description);
            case IMPORT_DATABASE -> this.fillImportDatabaseButton(builder, description);
            case IMPORT_TEMPLATE -> this.fillImportTemplateButton(builder, description);
            case EXPORT_CHALLENGES -> this.fillExportChallengesButton(builder, description);
            case LIBRARY -> this.fillLibraryButton(builder, description);
            case COMPLETE_WIPE -> this.fillCompleteWipeButton(builder, description);
            case CHALLENGE_WIPE -> this.fillChallengeWipeButton(builder, description);
            case USER_WIPE -> this.fillUserWipeButton(builder, description);
            default -> builder.icon(new ItemStack(Material.PAPER));
        }

        return builder.description(description).build();
    }


    /**
     * Fills the COMPLETE_USER_CHALLENGES button.
     */
    private void fillCompleteUserChallengesButton(PanelItemBuilder builder, List<String> description)
    {
        builder.icon(new ItemStack(Material.WRITTEN_BOOK));
        builder.clickHandler((panel, user, clickType, slot) -> {
            ListUsersPanel.open(this, ListUsersPanel.Mode.COMPLETE);
            return true;
        });

        description.add("");
        description.add(this.user.getTranslationOrNothing(Constants.CLICK_TO_OPEN));
    }


    /**
     * Fills the RESET_USER_CHALLENGES button.
     */
    private void fillResetUserChallengesButton(PanelItemBuilder builder, List<String> description)
    {
        builder.icon(new ItemStack(Material.WRITABLE_BOOK));
        builder.clickHandler((panel, user, clickType, slot) -> {
            if (clickType.isRightClick())
            {
                this.resetAllMode = !this.resetAllMode;
                this.build();
            }
            else
            {
                ListUsersPanel.open(this,
                    this.resetAllMode ? ListUsersPanel.Mode.RESET_ALL : ListUsersPanel.Mode.RESET);
            }

            return true;
        });
        builder.glow(this.resetAllMode);

        description.add("");
        description.add(this.user.getTranslationOrNothing(Constants.TIPS + "left-click-to-open"));
        description.add(this.user.getTranslationOrNothing(Constants.TIPS + "right-click-to-reset-all"));
    }


    /**
     * Fills the ADD_CHALLENGE button.
     */
    private void fillAddChallengeButton(PanelItemBuilder builder, List<String> description)
    {
        builder.icon(new ItemStack(Material.BOOK));
        builder.clickHandler((panel, user, clickType, slot) -> {

            String gameModePrefix = Utils.getGameMode(this.world).toLowerCase() + "_";

            // This consumer process new bundle creating with a name and id from given
            // consumer value..
            Consumer<String> challengeIdConsumer = value -> {
                if (value != null)
                {
                    ChallengeTypeSelector.open(this.user,
                        (type, requirements) -> EditChallengePanel.open(this,
                            this.addon.getChallengesManager().createChallenge(
                                gameModePrefix + Utils.sanitizeInput(value),
                                value,
                                type,
                                requirements)));
                }
                else
                {
                    // Operation is canceled. Open this panel again.
                    this.build();
                }
            };

            // This function checks if generator with a given ID already exist.
            Predicate<String> validationFunction = uniqueId ->
                !this.addon.getChallengesManager().containsChallenge(gameModePrefix + Utils.sanitizeInput(uniqueId));

            // Call a conversation API to get input string.
            ConversationUtils.createIDStringInput(challengeIdConsumer,
                validationFunction,
                this.user,
                this.user.getTranslation(Constants.CONVERSATIONS + "write-name"),
                this.user.getTranslation(Constants.CONVERSATIONS + "new-object-created",
                    Constants.PARAMETER_WORLD, this.world.getName()),
                Constants.CONVERSATIONS + "object-already-exists");

            return true;
        });

        description.add("");
        description.add(this.user.getTranslationOrNothing(Constants.TIPS + "click-to-create"));
    }


    /**
     * Fills the ADD_LEVEL button.
     */
    private void fillAddLevelButton(PanelItemBuilder builder, List<String> description)
    {
        builder.icon(new ItemStack(Material.BOOK));
        builder.clickHandler((panel, user, clickType, slot) -> {

            String gameModePrefix = Utils.getGameMode(this.world).toLowerCase() + "_";

            // This consumer process new bundle creating with a name and id from given
            // consumer value..
            Consumer<String> levelIdConsumer = value -> {
                if (value != null)
                {
                    EditLevelPanel.open(this,
                        this.addon.getChallengesManager().createLevel(
                            gameModePrefix + Utils.sanitizeInput(value),
                            value,
                            world));
                }
                else
                {
                    // Operation is canceled. Open this panel again.
                    this.build();
                }
            };

            // This function checks if generator with a given ID already exist.
            Predicate<String> validationFunction = uniqueId ->
                !this.addon.getChallengesManager().containsLevel(gameModePrefix + Utils.sanitizeInput(uniqueId));

            // Call a conversation API to get input string.
            ConversationUtils.createIDStringInput(levelIdConsumer,
                validationFunction,
                this.user,
                this.user.getTranslation(Constants.CONVERSATIONS + "write-name"),
                this.user.getTranslation(Constants.CONVERSATIONS + "new-object-created",
                    Constants.PARAMETER_GAMEMODE, Utils.getGameMode(this.world)),
                Constants.CONVERSATIONS + "object-already-exists");

            return true;
        });

        description.add("");
        description.add(this.user.getTranslationOrNothing(Constants.TIPS + "click-to-create"));
    }


    /**
     * Fills the EDIT_CHALLENGE button.
     */
    private void fillEditChallengeButton(PanelItemBuilder builder, List<String> description)
    {
        builder.icon(new ItemStack(Material.ANVIL));
        builder.clickHandler((panel, user, clickType, slot) -> {
            ListChallengesPanel.open(this, ListChallengesPanel.Mode.EDIT);
            return true;
        });

        description.add("");
        description.add(this.user.getTranslationOrNothing(Constants.CLICK_TO_OPEN));
    }


    /**
     * Fills the EDIT_LEVEL button.
     */
    private void fillEditLevelButton(PanelItemBuilder builder, List<String> description)
    {
        builder.icon(new ItemStack(Material.ANVIL));
        builder.clickHandler((panel, user, clickType, slot) -> {
            ListLevelsPanel.open(this, ListLevelsPanel.Mode.EDIT);
            return true;
        });

        description.add("");
        description.add(this.user.getTranslationOrNothing(Constants.CLICK_TO_OPEN));
    }


    /**
     * Fills the DELETE_CHALLENGE button.
     */
    private void fillDeleteChallengeButton(PanelItemBuilder builder, List<String> description)
    {
        builder.icon(new ItemStack(Material.LAVA_BUCKET));
        builder.clickHandler((panel, user, clickType, slot) -> {
            ListChallengesPanel.open(this, ListChallengesPanel.Mode.DELETE);
            return true;
        });

        description.add("");
        description.add(this.user.getTranslationOrNothing(Constants.CLICK_TO_OPEN));
    }


    /**
     * Fills the DELETE_LEVEL button.
     */
    private void fillDeleteLevelButton(PanelItemBuilder builder, List<String> description)
    {
        builder.icon(new ItemStack(Material.LAVA_BUCKET));
        builder.clickHandler((panel, user, clickType, slot) -> {
            ListLevelsPanel.open(this, ListLevelsPanel.Mode.DELETE);
            return true;
        });

        description.add("");
        description.add(this.user.getTranslationOrNothing(Constants.CLICK_TO_OPEN));
    }


    /**
     * Fills the EDIT_SETTINGS button.
     */
    private void fillEditSettingsButton(PanelItemBuilder builder, List<String> description)
    {
        builder.icon(new ItemStack(Material.CRAFTING_TABLE));
        builder.clickHandler((panel, user, clickType, slot) -> {
            EditSettingsPanel.open(this);
            return true;
        });

        description.add("");
        description.add(this.user.getTranslationOrNothing(Constants.CLICK_TO_OPEN));
    }


    /**
     * Fills the IMPORT_DATABASE button.
     */
    private void fillImportDatabaseButton(PanelItemBuilder builder, List<String> description)
    {
        builder.icon(new ItemStack(Material.BOOKSHELF));
        builder.clickHandler((panel, user, clickType, slot) -> {
            LibraryPanel.open(this, LibraryPanel.Library.DATABASE);
            return true;
        });
        builder.glow(true);

        description.add("");
        description.add(this.user.getTranslationOrNothing(Constants.CLICK_TO_OPEN));
    }


    /**
     * Fills the IMPORT_TEMPLATE button.
     */
    private void fillImportTemplateButton(PanelItemBuilder builder, List<String> description)
    {
        builder.icon(new ItemStack(Material.BOOKSHELF));
        builder.clickHandler((panel, user, clickType, slot) -> {
            LibraryPanel.open(this, LibraryPanel.Library.TEMPLATE);
            return true;
        });

        description.add("");
        description.add(this.user.getTranslationOrNothing(Constants.CLICK_TO_OPEN));
    }


    /**
     * Fills the EXPORT_CHALLENGES button.
     */
    private void fillExportChallengesButton(PanelItemBuilder builder, List<String> description)
    {
        builder.icon(new ItemStack(Material.HOPPER));
        builder.clickHandler((panel, user, clickType, slot) -> {

            // This consumer process file exporting after user input is returned.
            Consumer<String> fileNameConsumer = value -> {
                if (value != null)
                {
                    this.addon.getImportManager().generateDatabaseFile(this.user,
                        this.world,
                        Utils.sanitizeInput(value));
                }

                this.build();
            };

            // This function checks if file can be created.
            Predicate<String> validationFunction = fileName ->
            {
                String sanitizedName = Utils.sanitizeInput(fileName);
                return !new File(this.addon.getDataFolder(),
                    sanitizedName.endsWith(".json") ? sanitizedName : sanitizedName + ".json").exists();
            };

            // Call a conversation API to get input string.
            ConversationUtils.createIDStringInput(fileNameConsumer,
                validationFunction,
                this.user,
                this.user.getTranslation(Constants.CONVERSATIONS + "exported-file-name"),
                this.user.getTranslation(Constants.CONVERSATIONS + "database-export-completed",
                    Constants.PARAMETER_WORLD, world.getName()),
                Constants.CONVERSATIONS + "file-name-exist");

            return true;
        });

        description.add("");
        description.add(this.user.getTranslationOrNothing(Constants.TIPS + "click-to-export"));
    }


    /**
     * Fills the LIBRARY button.
     */
    private void fillLibraryButton(PanelItemBuilder builder, List<String> description)
    {
        if (!WebManager.isEnabled())
        {
            builder.icon(new ItemStack(Material.STRUCTURE_VOID));
            builder.clickHandler((panel, user, clickType, slot) -> true);

            description.add("");
            description.add(this.user.getTranslationOrNothing(Constants.CLICK_TO_OPEN));
        }
        else if (this.addon.getWebManager().getLibraryEntries().isEmpty())
        {
            // Catalog not yet available. Kick off an immediate download if one
            // hasn't been started already, and render a pending barrier.
            if (this.addon.getWebManager().getCatalogState() == WebManager.CatalogState.IDLE)
            {
                this.addon.getPlugin().getServer().getScheduler().
                    runTaskAsynchronously(this.addon.getPlugin(),
                        () -> this.addon.getWebManager().requestCatalogGitHubData(false));
            }

            builder.icon(new ItemStack(Material.BARRIER));
            builder.clickHandler((panel, user, clickType, slot) -> true);

            description.clear();
            description.add(this.user.getTranslation(Constants.BUTTON + "library.downloading"));
        }
        else
        {
            builder.icon(new ItemStack(Material.COBWEB));
            builder.clickHandler((panel, user, clickType, slot) -> {
                LibraryPanel.open(this, LibraryPanel.Library.WEB);
                return true;
            });

            description.add("");
            description.add(this.user.getTranslationOrNothing(Constants.CLICK_TO_OPEN));
        }
    }


    /**
     * Fills the COMPLETE_WIPE button.
     */
    private void fillCompleteWipeButton(PanelItemBuilder builder, List<String> description)
    {
        builder.icon(new ItemStack(Material.TNT));
        builder.clickHandler((panel, user, clickType, slot) -> {

            if (clickType.isRightClick())
            {
                this.wipeAll = false;
                this.build();
            }
            else
            {
                Consumer<Boolean> consumer = value -> {
                    if (Boolean.TRUE.equals(value))
                    {
                        this.addon.getChallengesManager().wipeDatabase(this.wipeAll,
                            Utils.getGameMode(this.world));
                    }

                    this.build();
                };

                // Create conversation that gets user acceptance to delete generator data.
                ConversationUtils.createConfirmation(
                    consumer,
                    this.user,
                    this.user.getTranslation(Constants.CONVERSATIONS + "confirm-all-data-deletion",
                        Constants.PARAMETER_GAMEMODE, Utils.getGameMode(this.world)),
                    this.user.getTranslation(Constants.CONVERSATIONS + "all-data-removed",
                        Constants.PARAMETER_GAMEMODE, Utils.getGameMode(this.world)));
            }

            return true;
        });
        builder.glow(true);

        description.add("");
        description.add(this.user.getTranslationOrNothing(Constants.TIPS + "left-click-to-wipe"));
        description.add(this.user.getTranslationOrNothing(Constants.TIPS + "right-click-to-switch"));
    }


    /**
     * Fills the CHALLENGE_WIPE button.
     */
    private void fillChallengeWipeButton(PanelItemBuilder builder, List<String> description)
    {
        builder.icon(new ItemStack(Material.TNT));
        builder.clickHandler((panel, user, clickType, slot) -> {

            if (clickType.isRightClick())
            {
                this.wipeAll = true;
                this.build();
            }
            else
            {
                Consumer<Boolean> consumer = value -> {
                    if (Boolean.TRUE.equals(value))
                    {
                        this.addon.getChallengesManager().wipeDatabase(this.wipeAll,
                            Utils.getGameMode(this.world));
                    }

                    this.build();
                };

                // Create conversation that gets user acceptance to delete generator data.
                ConversationUtils.createConfirmation(
                    consumer,
                    this.user,
                    this.user.getTranslation(Constants.CONVERSATIONS + "confirm-challenge-data-deletion",
                        Constants.PARAMETER_GAMEMODE, Utils.getGameMode(this.world)),
                    this.user.getTranslation(Constants.CONVERSATIONS + "challenge-data-removed",
                        Constants.PARAMETER_GAMEMODE, Utils.getGameMode(this.world)));
            }

            return true;
        });

        description.add("");
        description.add(this.user.getTranslationOrNothing(Constants.TIPS + "left-click-to-wipe"));
        description.add(this.user.getTranslationOrNothing(Constants.TIPS + "right-click-to-switch"));
    }


    /**
     * Fills the USER_WIPE button.
     */
    private void fillUserWipeButton(PanelItemBuilder builder, List<String> description)
    {
        builder.icon(new ItemStack(Material.TNT));
        builder.clickHandler((panel, user, clickType, slot) -> {

            Consumer<Boolean> consumer = value -> {
                if (Boolean.TRUE.equals(value))
                {
                    this.addon.getChallengesManager().wipePlayers(Utils.getGameMode(this.world));
                }

                this.build();
            };

            // Create conversation that gets user acceptance to delete generator data.
            ConversationUtils.createConfirmation(
                consumer,
                this.user,
                this.user.getTranslation(Constants.CONVERSATIONS + "confirm-user-data-deletion",
                    Constants.PARAMETER_GAMEMODE, Utils.getGameMode(this.world)),
                this.user.getTranslation(Constants.CONVERSATIONS + "user-data-removed",
                    Constants.PARAMETER_GAMEMODE, Utils.getGameMode(this.world)));

            return true;
        });

        description.add("");
        description.add(this.user.getTranslationOrNothing(Constants.TIPS + "click-to-wipe"));
    }



    // ---------------------------------------------------------------------
    // Section: Enums
    // ---------------------------------------------------------------------


    /**
     * This enum contains all button variations. Just for cleaner code.
     */
    private enum Button
    {
        COMPLETE_USER_CHALLENGES,
        RESET_USER_CHALLENGES,
        ADD_CHALLENGE,
        ADD_LEVEL,
        EDIT_CHALLENGE,
        EDIT_LEVEL,
        DELETE_CHALLENGE,
        DELETE_LEVEL,
        EDIT_SETTINGS,
        IMPORT_DATABASE,
        IMPORT_TEMPLATE,
        EXPORT_CHALLENGES,
        /**
         * Allows to remove whole database
         */
        COMPLETE_WIPE,
        /**
         * Allows to remove only challenges and levels
         */
        CHALLENGE_WIPE,
        /**
         * Allows to remove only players data
         */
        USER_WIPE,
        /**
         * Allows to access Web Library
         */
        LIBRARY
    }


    // ---------------------------------------------------------------------
    // Section: Variables
    // ---------------------------------------------------------------------

    /**
     * This indicates if Reset Challenges must work as reset all.
     */
    private boolean resetAllMode;

    /**
     * This indicates if wipe button should clear all data, or only challenges.
     */
    private boolean wipeAll;

    /**
     * Slot hosting the web-library button.
     */
    private static final int LIBRARY_SLOT = 33;

    /**
     * Currently open Panel, retained so the library button can be swapped in
     * place when the catalog finishes downloading.
     */
    private Panel activePanel;

    /**
     * Repeating task that polls for catalog readiness while the library button
     * is rendered as a pending barrier.
     */
    private BukkitTask libraryRefreshTask;


    /**
     * Cancels the library refresh task when the admin panel is closed.
     */
    private class RefreshCanceller implements PanelListener
    {
        @Override
        public void onInventoryClick(User user, InventoryClickEvent event)
        {
            // no-op
        }


        @Override
        public void onInventoryClose(InventoryCloseEvent event)
        {
            if (AdminPanel.this.libraryRefreshTask != null)
            {
                AdminPanel.this.libraryRefreshTask.cancel();
                AdminPanel.this.libraryRefreshTask = null;
            }
            AdminPanel.this.activePanel = null;
        }


        @Override
        public void setup()
        {
            // no-op
        }
    }
}