//
// Created by BONNe
// Copyright - 2020
//


package world.bentobox.challenges.utils;


/**
 * This class contains String constants used in messages and guis.
 */
public class Constants
{
    private Constants()
    {
        // Constants only
    }


    /**
     * Reference string to ADDON_NAME in translations.
     */
    public static final String ADDON_NAME = "challenges.";

// ---------------------------------------------------------------------
// Section: Commands
// ---------------------------------------------------------------------


    /**
     * Reference string to Commands in translations.
     */
    public static final String COMMANDS = ADDON_NAME + "commands.";

    /**
     * Reference string to Admin in translations.
     */
    public static final String ADMIN_COMMANDS = COMMANDS + "admin.";

    /**
     * Reference string to Player in translations.
     */
    public static final String PLAYER_COMMANDS = COMMANDS + "player.";

// ---------------------------------------------------------------------
// Section: GUI
// ---------------------------------------------------------------------

    /**
     * Reference string to GUI in translations.
     */
    public static final String GUI = ADDON_NAME + "gui.";

    /**
     * Reference string to TITLE in translations.
     */
    public static final String TITLE = GUI + "titles.";

    /**
     * Reference string to BUTTON in translations.
     */
    public static final String BUTTON = GUI + "buttons.";

    /**
     * Reference string to TIPS in translations.
     */
    public static final String TIPS = GUI + "tips.";

    /**
     * Reference string to DESCRIPTION in translations.
     */
    public static final String DESCRIPTIONS = GUI + "descriptions.";

    /**
     * Reference string to Messages in translations.
     */
    public static final String MESSAGES = ADDON_NAME + "messages.";

    /**
     * Reference string to Errors in translations.
     */
    public static final String ERRORS = ADDON_NAME + "errors.";

    /**
     * Reference string to Questions in translations.
     */
    public static final String CONVERSATIONS = ADDON_NAME + "conversations.";

// ---------------------------------------------------------------------
// Section: Other
// ---------------------------------------------------------------------

    /**
     * Reference string to materials in translations.
     */
    public static final String MATERIALS = ADDON_NAME + "materials.";

    /**
     * Reference string to entities in translations.
     */
    public static final String ENTITIES = ADDON_NAME + "entities.";

    /**
     * Reference string to environments in translations.
     */
    public static final String ENVIRONMENTS = ADDON_NAME + "environments.";

    /**
     * Reference string to statistics in translations.
     */
    public static final String STATISTICS = ADDON_NAME + "statistics.";

    /**
     * Reference string to item stacks in translations.
     */
    public static final String ITEM_STACKS = ADDON_NAME + "item-stacks.";

// ---------------------------------------------------------------------
// Section: Parameters
// ---------------------------------------------------------------------

    /**
     * Reference string to gamemode parameter in translations.
     */
    public static final String PARAMETER_GAMEMODE = "[gamemode]";

    /**
     * Reference string to world parameter in translations.
     */
    public static final String PARAMETER_WORLD = "[world]";

    /**
     * Reference string to value parameter in translations.
     */
    public static final String PARAMETER_VALUE = "[value]";

    /**
     * Reference string to block parameter in translations.
     */
    public static final String PARAMETER_MATERIAL = "[material]";

    /**
     * Reference string to entity parameter in translations.
     */
    public static final String PARAMETER_ENTITY = "[entity]";

    /**
     * Reference string to environment parameter in translations.
     */
    public static final String PARAMETER_ENVIRONMENT = "[environment]";
    
    /**
     * Reference string to file parameter in translations.
     */
    public static final String PARAMETER_FILE = "[file]";

    /**
     * Reference string to id parameter in translations.
     */
    public static final String PARAMETER_ID = "[id]";

    /**
     * Reference string to min parameter in translations.
     */
    public static final String PARAMETER_MIN = "[min]";

    /**
     * Reference string to max parameter in translations.
     */
    public static final String PARAMETER_MAX = "[max]";

    /**
     * Reference to an author parameter in translation.
     */
    public static final String PARAMETER_AUTHOR = "[author]";

    /**
     * Reference to an lang parameter in translation.
     */
    public static final String PARAMETER_LANG = "[lang]";

    /**
     * Reference to an version parameter in translation.
     */
    public static final String PARAMETER_VERSION = "[version]";

    /**
     * Reference to island in translations.
     */
    public static final String PARAMETER_ISLAND = "[island]";

    /**
     * Reference string to number parameter in translations.
     */
    public static final String PARAMETER_NUMBER = "[number]";

    /**
     * Reference string to permission parameter in translations.
     */
    public static final String PARAMETER_PERMISSION = "[permission]";

    /**
     * Reference string to player parameter in translations.
     */
    public static final String PARAMETER_PLAYER = "[player]";

    /**
     * Reference string to owner parameter in translations.
     */
    public static final String PARAMETER_OWNER = "[owner]";

    /**
     * Reference string to name parameter in translations.
     */
    public static final String PARAMETER_NAME = "[name]";

    /**
     * Reference string to level parameter in translations.
     */
    public static final String PARAMETER_LEVEL = "[level]";
    
    /**
     * Reference string to description parameter in translations.
     */
    public static final String PARAMETER_DESCRIPTION = "[description]";

    /**
     * Reference string to challenge parameter in translations.
     */
    public static final String PARAMETER_CHALLENGE = "[challenge]";

    /**
     * Regex escape chars.
     */
    public static final String ESC = "\\";

// ---------------------------------------------------------------------
// Section: GUI Description Keys
// ---------------------------------------------------------------------

    public static final String DESCRIPTION_KEY = "description";

    public static final String TITLE_KEY = "title";

    public static final String VALUE_KEY = "value";

    public static final String ENABLED_KEY = "enabled";

    public static final String DISABLED_KEY = "disabled";

// ---------------------------------------------------------------------
// Section: GUI Tip Keys
// ---------------------------------------------------------------------

    public static final String CLICK_TO_CHANGE = TIPS + "click-to-change";

    public static final String CLICK_TO_ADD = TIPS + "click-to-add";

    public static final String CLICK_TO_TOGGLE = TIPS + "click-to-toggle";

    public static final String CLICK_TO_OPEN = TIPS + "click-to-open";

    public static final String SHIFT_CLICK_TO_RESET = TIPS + "shift-click-to-reset";

// ---------------------------------------------------------------------
// Section: Conversation Keys
// ---------------------------------------------------------------------

    public static final String INPUT_NUMBER = CONVERSATIONS + "input-number";

    public static final String CANCEL_STRING = CONVERSATIONS + "cancel-string";

    public static final String CANCELLED = CONVERSATIONS + "cancelled";

    public static final String CONFIRM_INSTRUCTION = CONVERSATIONS + "confirm-instruction";

    public static final String PREFIX = CONVERSATIONS + "prefix";

// ---------------------------------------------------------------------
// Section: Additional Parameters
// ---------------------------------------------------------------------

    public static final String PARAMETER_ITEM = "[item]";

    public static final String PARAMETER_ITEMS = "[items]";

    public static final String PARAMETER_AMOUNT = "[amount]";

    public static final String PARAMETER_STATISTIC = "[statistic]";

    public static final String PARAMETER_TARGET = "[target]";

    public static final String PARAMETER_STATUS = "[status]";

    public static final String PARAMETER_REWARDS = "[rewards]";

    public static final String PARAMETER_EXPERIENCE = "[experience]";

    public static final String PARAMETER_MONEY = "[money]";

    public static final String PARAMETER_COMMAND = "[command]";

    public static final String PARAMETER_COMMANDS = "[commands]";

    public static final String PARAMETER_TEXT = "[text]";

    public static final String PARAMETER_TYPE = "[type]";

    public static final String PARAMETER_META = "[meta]";

// ---------------------------------------------------------------------
// Section: Error Keys
// ---------------------------------------------------------------------

    public static final String LOAD_ERROR = ERRORS + "load-error";

    public static final String INCORRECT = ERRORS + "incorrect";

    public static final String YOU_STILL_NEED = ERRORS + "you-still-need";

// ---------------------------------------------------------------------
// Section: Panel Description Suffixes
// ---------------------------------------------------------------------

    public static final String BLOCKS_VALUE = "blocks-value";

    public static final String BLOCK_VALUE = "block-value";

    public static final String ITEMS_VALUE = "items-value";

    public static final String ITEM_VALUE = "item-value";

    public static final String ITEM_TITLE = "item-title";

    public static final String COMMANDS_TITLE = "commands-title";

    public static final String EXPERIENCE_KEY = "experience";

    public static final String MONEY_KEY = "money";

    public static final String COMMAND_KEY = "command";

// ---------------------------------------------------------------------
// Section: Misc
// ---------------------------------------------------------------------

    public static final String CHALLENGES_CHALLENGES = "challenges.challenges.";

    public static final String BLANK_LINE_REGEX = "(?m)^[ \\t]*\\r?\\n";

    public static final String DOT_NAME = ".name";

    public static final String DOT_DESCRIPTION = ".description";

    public static final String META_PREFIX = ITEM_STACKS + "meta.";

    public static final String GENERIC = ITEM_STACKS + "generic";

    public static final String JSON_EXTENSION = ".json";

// ---------------------------------------------------------------------
// Section: Panel Type Builder Keys
// ---------------------------------------------------------------------

    public static final String CHALLENGE_BUILDER_KEY = "CHALLENGE";

    public static final String LEVEL_BUILDER_KEY = "LEVEL";

    public static final String GAMEMODE_BUILDER_KEY = "GAMEMODE";

// ---------------------------------------------------------------------
// Section: Handler Keys
// ---------------------------------------------------------------------

    public static final String WORLD_NAME_KEY = "world-name";

    public static final String CHALLENGE_NAME_KEY = "challenge-name";

    public static final String LEVEL_NAME_KEY = "level-name";

// ---------------------------------------------------------------------
// Section: Import Manager Keys
// ---------------------------------------------------------------------

    public static final String CHALLENGES_KEY = "challenges";

    public static final String ENVIRONMENTS_KEY = "environments";

    public static final String ITEMS_KEY = "items";

    public static final String PERMISSIONS_KEY = "permissions";

    public static final String COMMANDS_KEY = "commands";
}
