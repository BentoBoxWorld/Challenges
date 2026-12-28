package world.bentobox.challenges.commands.admin;


import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import world.bentobox.bentobox.api.addons.Addon;
import world.bentobox.bentobox.api.commands.CompositeCommand;
import world.bentobox.bentobox.api.localization.TextVariables;
import world.bentobox.bentobox.api.user.User;
import world.bentobox.bentobox.util.Util;
import world.bentobox.challenges.ChallengesAddon;
import world.bentobox.challenges.database.object.Challenge;
import world.bentobox.challenges.utils.Constants;
import world.bentobox.challenges.utils.Utils;


/**
 * This command allows completing challenges without a gui.
 */
public class CompleteCommand extends CompositeCommand
{
	/**
	 * Default constructor for Composite Command.
	 * @param addon Challenges addon.
	 * @param cmd Parent Command.
	 */
	public CompleteCommand(Addon addon, CompositeCommand cmd)
	{
		super(addon, cmd, "complete");
		this.addon = (ChallengesAddon) addon;
	}


	/**
	 * {@inheritDoc}
	 */
	@Override
	public void setup()
	{
		this.setPermission("complete");
		this.setParametersHelp("challenges.commands.admin.complete.parameters");
		this.setDescription("challenges.commands.admin.complete.description");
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
			return this.completeChallenge(user, args.getFirst(), args.get(1));
		}

		this.showHelp(this, user);
		return false;
	}


	/**
	 * Completes the challenge for the player.
	 * @param user User who runs the command.
	 * @param playerName Name of the player.
	 * @param challengeId Challenge id without the game mode prefix.
	 * @return true if the player and challenge exist.
	 */
	private boolean completeChallenge(User user, String playerName, String challengeId)
	{
		UUID targetUUID = this.getPlayers().getUUID(playerName);

		if (targetUUID == null)
		{
			this.report(user, true, "Unknown player name " + playerName,
				"general.errors.unknown-player", TextVariables.NAME, playerName);
			return false;
		}

		// Add world name back at the start
		String challengeName = Utils.getGameMode(this.getWorld()) + "_" + challengeId;
		Challenge challenge = this.addon.getChallengesManager().getChallenge(challengeName);
		User target = User.getInstance(targetUUID);

		if (challenge == null)
		{
			this.report(user, true, "Unknown challenge " + challengeId, Constants.ERRORS + "unknown-challenge");
			return false;
		}

		if (this.addon.getChallengesManager().isChallengeComplete(targetUUID, this.getWorld(), challenge))
		{
			this.report(user, false, "Challenge was already completed", Constants.MESSAGES + "already-completed");
			return true;
		}

		this.addon.getChallengesManager().setChallengeComplete(
			targetUUID, this.getWorld(), challenge, user.getUniqueId());

		// Try to complete the level if all challenges are done
		this.addon.getChallengesManager().tryCompleteLevelAdmin(target, this.getWorld(), challenge);

		this.report(user, false,
			"Challenge " + challenge.getFriendlyName() + " completed for player " + target.getName(),
			Constants.MESSAGES + "completed",
			Constants.PARAMETER_NAME, challenge.getFriendlyName(),
			Constants.PARAMETER_PLAYER, target.getName());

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
			case 3 ->
				// Create suggestions with all challenges that is available for users.
				returnList.addAll(Util.getOnlinePlayerList(user));
			case 4 ->
				// Create suggestions with all challenges that is available for users.
				returnList.addAll(this.addon.getChallengesManager().getAllChallengesNames(this.getWorld()).stream().
						map(challenge -> challenge.substring(Utils.getGameMode(this.getWorld()).length() + 1)).toList());
			default ->
				returnList.add("help");
		}

		return Optional.of(Util.tabLimit(returnList, lastString));
	}


// ---------------------------------------------------------------------
// Section: Variables
// ---------------------------------------------------------------------

	/**
	 * Variable that holds challenge addon. Single casting.
	 */
	private final ChallengesAddon addon;
}
