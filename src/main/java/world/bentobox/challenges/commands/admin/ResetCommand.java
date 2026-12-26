package world.bentobox.challenges.commands.admin;


import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import world.bentobox.bentobox.api.addons.Addon;
import world.bentobox.bentobox.api.commands.CompositeCommand;
import world.bentobox.bentobox.api.commands.ConfirmableCommand;
import world.bentobox.bentobox.api.localization.TextVariables;
import world.bentobox.bentobox.api.user.User;
import world.bentobox.bentobox.util.Util;
import world.bentobox.challenges.ChallengesAddon;
import world.bentobox.challenges.database.object.Challenge;
import world.bentobox.challenges.utils.Constants;
import world.bentobox.challenges.utils.Utils;


/**
 * This command allows resetting challenges without a gui.
 */
public class ResetCommand extends ConfirmableCommand
{
    /**
     * Command label, permission and message key.
     */
    private static final String RESET = "reset";

    /**
     * Default constructor for Composite Command.
     * @param addon Challenges addon.
     * @param cmd Parent Command.
     */
    public ResetCommand(Addon addon, CompositeCommand cmd)
    {
        super(addon, cmd, RESET);
        this.addon = (ChallengesAddon) addon;
    }


    /**
     * {@inheritDoc}
     */
    @Override
    public void setup()
    {
        this.setPermission(RESET);
        this.setParametersHelp("challenges.commands.admin.reset.parameters");
        this.setDescription("challenges.commands.admin.reset.description");
    }


    /**
     * {@inheritDoc}
     */
    @Override
    public boolean execute(User user, String label, List<String> args)
    {
        if (args.size() < 2)
        {
            this.report(user, true, "Missing parameters",
                Constants.ERRORS + (args.isEmpty() ? "no-name" : "missing-arguments"));
        }
        else if (!args.get(1).isEmpty())
        {
            return this.reset(user, args.getFirst(), args.get(1));
        }

        this.showHelp(this, user);
        return false;
    }


    /**
     * Resets the challenge, or all of them, for the player or everyone.
     * @param user User who runs the command.
     * @param playerName Name of the player.
     * @param challengeId Challenge id without the game mode prefix.
     * @return true if the player and challenge exist.
     */
    private boolean reset(User user, String playerName, String challengeId)
    {
        if (playerName.equals(EVERYONE))
        {
            return this.resetForEveryone(user, challengeId);
        }

        UUID targetUUID = this.getPlayers().getUUID(playerName);

        if (targetUUID == null)
        {
            if (playerName.equalsIgnoreCase("all"))
            {
                // "all" could be somebody's name, so it means everyone only if there is no such player.
                return this.resetForEveryone(user, challengeId);
            }

            this.report(user, true, "Unknown player name " + playerName,
                Constants.ERRORS + "unknown-player", TextVariables.NAME, playerName);
            return false;
        }

        User target = User.getInstance(targetUUID);

        if (challengeId.equals("all"))
        {
            this.addon.getChallengesManager().resetAllChallenges(targetUUID, this.getWorld(), user.getUniqueId());

            this.report(user, false, "All challenges for user " + target.getName() + " was reset!",
                Constants.MESSAGES + "reset-all", Constants.PARAMETER_PLAYER, target.getName());

            return true;
        }

        // Add world name back at the start
        String challengeName = Utils.getGameMode(this.getWorld()) + "_" + challengeId;
        Challenge challenge = this.addon.getChallengesManager().getChallenge(challengeName);

        if (challenge == null)
        {
            this.report(user, true, "Unknown challenge " + challengeId, Constants.ERRORS + "unknown-challenge");
            return false;
        }

        if (this.addon.getChallengesManager().isChallengeComplete(targetUUID, this.getWorld(), challenge))
        {
            this.addon.getChallengesManager().resetChallenge(targetUUID, this.getWorld(), challenge, user.getUniqueId());

            this.report(user, false,
                "Challenge " + challenge.getFriendlyName() + " was reset for player " + target.getName(),
                Constants.MESSAGES + RESET,
                Constants.PARAMETER_NAME, challenge.getFriendlyName(),
                Constants.PARAMETER_PLAYER, target.getName());
        }
        else
        {
            this.report(user, false, "Challenge is not completed yet", Constants.MESSAGES + "not-completed");
        }

        return true;
    }


    /**
     * Sends the message to the player, or writes the text in the console if a player does not use the command.
     * @param user User who runs the command.
     * @param isError true if the console text is an error.
     * @param consoleText Text for the console.
     * @param message Translation key for the player.
     * @param parameters Translation parameters.
     */
    private void report(User user, boolean isError, String consoleText, String message, String... parameters)
    {
        if (user.isPlayer())
        {
            Utils.sendMessage(user, this.getWorld(), message, parameters);
        }
        else if (isError)
        {
            this.addon.logError(consoleText);
        }
        else
        {
            this.addon.log(consoleText);
        }
    }


    /**
     * Resets one challenge for every player who has completed it. A player is asked to confirm first; the
     * console is not, so that the command can be used in scripts.
     *
     * @param user User who runs the command.
     * @param name Challenge name without the game mode prefix.
     * @return true if the challenge exists.
     */
    private boolean resetForEveryone(User user, String name)
    {
        Challenge challenge = this.addon.getChallengesManager().
            getChallenge(Utils.getGameMode(this.getWorld()) + "_" + name);

        if (challenge == null)
        {
            if (user.isPlayer())
            {
                Utils.sendMessage(user, this.getWorld(), Constants.ERRORS + "unknown-challenge");
            }
            else
            {
                this.addon.logError("Unknown challenge " + name);
            }

            return false;
        }

        if (user.isPlayer())
        {
            this.askConfirmation(user,
                user.getTranslation(this.getWorld(),
                    Constants.MESSAGES + "reset-everyone-confirm",
                    Constants.PARAMETER_NAME, challenge.getFriendlyName()),
                () -> this.runResetForEveryone(user, challenge));
        }
        else
        {
            this.runResetForEveryone(user, challenge);
        }

        return true;
    }


    private void runResetForEveryone(User user, Challenge challenge)
    {
        this.addon.getChallengesManager().resetChallengeForEveryone(challenge, user.getUniqueId()).
            whenComplete((count, error) -> {
                if (error != null)
                {
                    this.addon.logError("Could not reset challenge " + challenge.getUniqueId() +
                        " for everyone: " + error.getMessage());

                    if (user.isPlayer())
                    {
                        user.sendMessage("general.errors.general");
                    }
                }
                else if (user.isPlayer())
                {
                    Utils.sendMessage(user,
                        this.getWorld(),
                        Constants.MESSAGES + "reset-everyone",
                        Constants.PARAMETER_NAME, challenge.getFriendlyName(),
                        Constants.PARAMETER_NUMBER, String.valueOf(count));
                }
                else
                {
                    this.addon.log("Challenge " + challenge.getFriendlyName() +
                        " was reset for everyone who completed it: " + count);
                }
            });
    }


    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<List<String>> tabComplete(User user, String alias, List<String> args)
    {
        String lastString = args.getLast();

        final List<String> returnList = new ArrayList<>();
        final int size = args.size();

        switch (size)
        {
            case 3 -> {
                // Create suggestions with all players that are available for users.
                returnList.addAll(Util.getOnlinePlayerList(user));
                returnList.add(EVERYONE);
            }
            case 4 -> {
                // Create suggestions with all challenges that is available for users.
                returnList.addAll(this.addon.getChallengesManager().getAllChallengesNames(this.getWorld()).stream().
                        map(challenge -> challenge.substring(Utils.getGameMode(this.getWorld()).length() + 1)).toList());
                if (!EVERYONE.equals(args.get(2)))
                {
                    returnList.add("all");
                }
            }
            default ->
                returnList.add("help");
        }

        return Optional.of(Util.tabLimit(returnList, lastString));
    }


// ---------------------------------------------------------------------
// Section: Variables
// ---------------------------------------------------------------------

    /**
     * Used in place of a player name to reset a challenge for every player.
     */
    private static final String EVERYONE = "*";

    /**
     * Variable that holds challenge addon. Single casting.
     */
    private final ChallengesAddon addon;
}
