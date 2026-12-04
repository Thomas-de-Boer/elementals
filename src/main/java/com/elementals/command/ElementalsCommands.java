package com.elementals.command;

import com.elementals.ability.Abilities;
import com.elementals.ability.Ability;
import com.elementals.bending.BendingAttachments;
import com.elementals.bending.BendingData;
import com.elementals.bending.AbilityLevels;
import com.elementals.bending.BendingLevels;
import com.elementals.bending.BendingStyle;
import com.elementals.chi.Chi;
import com.elementals.item.ModItems;
import com.elementals.network.ModNetworking;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.elementals.ability.AbilityHandler;
import com.elementals.water.WaterPouch;
import com.elementals.ability.FailureOutcome;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import java.util.Locale;

/**
 * Debug commands for testing (needs cheats / op):
 * <pre>
 * /elementals info [player]
 * /elementals style (water|earth|fire|air|none) [players]
 * /elementals level &lt;1-50&gt; [players]   (every ability of the style)
 * /elementals level &lt;ability&gt; &lt;1-50&gt; [players]
 * /elementals chi (fill|&lt;amount&gt;) [players]
 * /elementals guide [players]   (gives the Bending Basics book)
 * /elementals books [players]   (gives every skill book)
 * /elementals learn &lt;ability&gt; [players]
 * /elementals forget &lt;ability&gt; [players]
 * </pre>
 */
public final class ElementalsCommands {
	private static final DynamicCommandExceptionType UNKNOWN_ABILITY =
			new DynamicCommandExceptionType(name -> Component.translatable("commands.elementals.unknown_ability", name));

	private ElementalsCommands() {
	}

	public static void init() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> register(dispatcher));
	}

	private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		LiteralArgumentBuilder<CommandSourceStack> style = literal("style");
		for (BendingStyle s : BendingStyle.values()) {
			style.then(withTargets(literal(s.getSerializedName()), p -> setStyle(p, Optional.of(s))));
		}
		style.then(withTargets(literal("none"), p -> setStyle(p, Optional.empty())));

		// /elementals fail <ability> <outcome> [players]: run a wrong-sequence outcome on purpose.
		RequiredArgumentBuilder<CommandSourceStack, String> fail = argument("ability", StringArgumentType.word())
				.suggests((ctx, builder) -> SharedSuggestionProvider.suggest(Abilities.all().stream().filter(Ability::hasSequence).map(a -> a.id().getPath()), builder));
		for (FailureOutcome outcome : FailureOutcome.values()) {
			fail.then(withTargets(literal(outcome.name().toLowerCase(Locale.ROOT)),
					(ctx, p) -> AbilityHandler.forceOutcome(p, ability(ctx), outcome)));
		}

		// /elementals cast <ability> [players]: fire an ability without typing its sequence.
		RequiredArgumentBuilder<CommandSourceStack, String> cast = withTargets(argument("ability", StringArgumentType.word())
				.suggests((ctx, builder) -> SharedSuggestionProvider.suggest(Abilities.all().stream().filter(Ability::hasSequence).map(a -> a.id().getPath()), builder)),
				(ctx, p) -> AbilityHandler.forceSuccess(p, ability(ctx)));

		// /elementals dummy [players], dummy turret <shot> [players], dummy remove.
		LiteralArgumentBuilder<CommandSourceStack> turret = literal("turret");
		for (DebugDummies.Shot shot : DebugDummies.Shot.values()) {
			turret.then(withTargets(literal(shot.commandName()), p -> DebugDummies.spawnTurret(p, shot)));
		}
		LiteralArgumentBuilder<CommandSourceStack> dummy = withTargets(literal("dummy"), DebugDummies::spawnTarget)
				.then(turret)
				.then(withTargets(literal("remove"), (ctx, p) -> {
					int removed = DebugDummies.removeNear(p);
					ctx.getSource().sendSuccess(() -> Component.literal("Removed " + removed + " dummies"), false);
				}));

		dispatcher.register(literal("elementals")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(literal("info")
						.executes(ctx -> info(ctx.getSource(), ctx.getSource().getPlayerOrException()))
						.then(argument("player", EntityArgument.player())
								.executes(ctx -> info(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
				.then(style)
				.then(literal("fail").then(fail))
				.then(literal("cast").then(cast))
				.then(dummy)
				.then(withTargets(literal("water"), WaterPouch::fill))
				.then(withTargets(literal("guide"), ModItems::giveBendingBasics))
				.then(withTargets(literal("books"), ModItems::giveSkillBooks))
				.then(literal("learn").then(withTargets(abilityArgument(), (ctx, p) -> setLearned(p, ability(ctx), true))))
				.then(literal("forget").then(withTargets(abilityArgument(), (ctx, p) -> setLearned(p, ability(ctx), false))))
				// /elementals level <1-50> [players]: every ability of the style; level <ability> <1-50> [players]: one ability.
				.then(literal("level")
						.then(withTargets(argument("level", IntegerArgumentType.integer(BendingLevels.MIN_LEVEL, BendingLevels.MAX_LEVEL)),
								(ctx, p) -> {
									int level = IntegerArgumentType.getInteger(ctx, "level");
									for (Ability a : AbilityLevels.known(BendingAttachments.get(p))) AbilityLevels.setLevel(p, a, level);
									Chi.set(p, Chi.get(p)); // clamp to the new max
								}))
						.then(argument("ability", StringArgumentType.word())
								.suggests((ctx, builder) -> SharedSuggestionProvider.suggest(Abilities.all().stream().map(a -> a.id().getPath()), builder))
								.then(withTargets(argument("level", IntegerArgumentType.integer(BendingLevels.MIN_LEVEL, BendingLevels.MAX_LEVEL)),
										(ctx, p) -> {
											AbilityLevels.setLevel(p, ability(ctx), IntegerArgumentType.getInteger(ctx, "level"));
											Chi.set(p, Chi.get(p));
										}))))
				.then(literal("chi")
						.then(withTargets(literal("fill"), Chi::fill))
						.then(withTargets(literal("infinite"), (ctx, p) -> {
							boolean on = Chi.toggleInfinite(p);
							ctx.getSource().sendSuccess(() -> Component.literal("Free chi " + (on ? "on" : "off") + " for ")
									.append(p.getDisplayName()), false);
						}))
						.then(withTargets(argument("amount", FloatArgumentType.floatArg(0)),
								(ctx, p) -> Chi.set(p, FloatArgumentType.getFloat(ctx, "amount"))))));
	}

	private interface PlayerAction {
		void apply(CommandContext<CommandSourceStack> ctx, ServerPlayer player) throws CommandSyntaxException;
	}

	private static <T extends com.mojang.brigadier.builder.ArgumentBuilder<CommandSourceStack, T>> T withTargets(T node, Consumer<ServerPlayer> action) {
		return withTargets(node, (ctx, p) -> action.accept(p));
	}

	/** Adds "run on yourself" and "run on [players]" to a command node. */
	private static <T extends com.mojang.brigadier.builder.ArgumentBuilder<CommandSourceStack, T>> T withTargets(T node, PlayerAction action) {
		return node
				.executes(ctx -> run(ctx, List.of(ctx.getSource().getPlayerOrException()), action))
				.then(argument("players", EntityArgument.players())
						.executes(ctx -> run(ctx, EntityArgument.getPlayers(ctx, "players"), action)));
	}

	private static int run(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> players, PlayerAction action) throws CommandSyntaxException {
		for (ServerPlayer player : players) {
			action.apply(ctx, player);
			info(ctx.getSource(), player);
		}
		return players.size();
	}

	/** An ability name such as {@code freeze}. Suggests the abilities that must be learned from a book. */
	private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String> abilityArgument() {
		return argument("ability", StringArgumentType.word()).suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
				Abilities.all().stream().filter(Ability::requiresLearning).map(a -> a.id().getPath()), builder));
	}

	private static Ability ability(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		String name = StringArgumentType.getString(ctx, "ability");
		Ability ability = Abilities.get(com.elementals.Elementals.id(name));
		if (ability == null) throw UNKNOWN_ABILITY.create(name);
		return ability;
	}

	private static void setLearned(ServerPlayer player, Ability ability, boolean learned) {
		BendingAttachments.set(player, BendingAttachments.get(player).withLearnedSkill(ability.id(), learned));
	}

	private static void setStyle(ServerPlayer player, Optional<BendingStyle> style) {
		BendingAttachments.set(player, BendingAttachments.get(player).withStyle(style));
		if (style.equals(Optional.of(BendingStyle.AIR))) com.elementals.item.GliderStaffItem.giveIfMissing(player);
		if (style.isEmpty()) ModNetworking.openPickerIfNeeded(player);
	}

	private static int info(CommandSourceStack source, ServerPlayer player) {
		BendingData data = BendingAttachments.get(player);
		Component styleName = data.style().map(BendingStyle::displayName).orElse(Component.translatable("bending_style.elementals.none"));
		source.sendSuccess(() -> Component.translatable("commands.elementals.info",
				player.getDisplayName(), styleName, data.level(), BendingLevels.title(data.level()),
				(int) Chi.get(player), Chi.max(player)), false);
		// The ability levels of the style, e.g. "Water Whip 5, Water Ball 3".
		var line = Component.empty();
		for (Ability a : AbilityLevels.known(data)) {
			if (!line.getSiblings().isEmpty()) line.append(", ");
			line.append(a.displayName()).append(" " + data.abilityLevel(a.id()));
		}
		if (!line.getSiblings().isEmpty()) source.sendSuccess(() -> line, false);
		return 1;
	}
}
