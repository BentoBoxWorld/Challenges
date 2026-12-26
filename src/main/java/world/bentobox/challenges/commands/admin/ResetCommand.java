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
        if (args.isEmpty())
        {
            if (user.isPlayer())
            {
                Utils.sendMessage(user, this.getWorld(), Constants.ERRORS + "no-name");
            }
            else
            {
                this.addon.logError("Missing parameters");
            }
        }
        else if (args.size() < 2)
        {
            if (user.isPlayer())
            {
                Utils.sendMessage(user, this.getWorld(), Constants.ERRORS + "missing-arguments");
            }
            else
            {
                this.addon.logError("Missing parameters");
            }
        }
        else if (!args.get(1).isEmpty())
        {
            if (args.getFirst().equals(EVERYONE))
            {
                return this.resetForEveryone(user, args.get(1));
            }

            UUID targetUUID = this.getPlayers().getUUID(args.getFirst());

            if (targetUUID == null && args.getFirst().equalsIgnoreCase("all"))
            {
                // "all" could be somebody's name, so it means everyone only if there is no such player.
                return this.resetForEveryone(user, args.get(1));
            }

            if (targetUUID == null)
            {
                if (user.isPlayer())
                {
                    Utils.sendMessage(user,
                        this.getWorld(),
                        Constants.ERRORS + "unknown-player",
                        TextVariables.NAME,
                        args.getFirst());
                }
                else
                {
                    this.addon.logError("Unknown player name " + args.getFirst());
                }

                return false;
            }
            
            User target = User.getInstance(targetUUID);
            // Add world name back at the start

            if (args.get(1).equals("all"))
            {
                this.addon.getChallengesManager().resetAllChallenges(targetUUID, this.getWorld(), user.getUniqueId());

                if (user.isPlayer())
                {
                    Utils.sendMessage(user,
                        this.getWorld(),
                        Constants.MESSAGES + "reset-all",
                        Constants.PARAMETER_PLAYER,
                        target.getName());
                }
                else
                {
                    this.addon.log("All challenges for user " + target.getName() + " was reset!");
                }

                return true;
            }
            else
            {
                String challengeName = Utils.getGameMode(this.getWorld()) + "_" + args.get(1);
                Challenge challenge = this.addon.getChallengesManager().getChallenge(challengeName);

                if (challenge != null)
                {
                    if (this.addon.getChallengesManager().isChallengeComplete(targetUUID, this.getWorld(), challenge))
                    {
                        this.addon.getChallengesManager().resetChallenge(targetUUID, this.getWorld(), challenge, user.getUniqueId());

                        if (user.isPlayer())
                        {
                            Utils.sendMessage(user,
                                this.getWorld(),
                                Constants.MESSAGES + RESET,
                                Constants.PARAMETER_NAME, challenge.getFriendlyName(),
                                Constants.PARAMETER_PLAYER, target.getName());
                        }
                        else
                        {
                            this.addon.log("Challenge " + challenge.getFriendlyName() + " was reset for player " +
                                target.getName());
                        }
                    }
                    else
                    {
                        if (user.isPlayer())
                        {
                            Utils.sendMessage(user,
                                this.getWorld(),
                                Constants.MESSAGES + "not-completed");
                        }
                        else
                        {
                            this.addon.log("Challenge is not completed yet");
                        }
                    }

                    return true;
                }
                else
                {
                    if (user.isPlayer())
                    {
                        Utils.sendMessage(user,
                            this.getWorld(),
                            Constants.ERRORS + "unknown-challenge");
                    }
                    else
                    {
                        this.addon.logError("Unknown challenge " + args.get(1));
                    }

                    return false;
                }
            }
        }

        this.showHelp(this, user);
        return false;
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
