package com.elementals.item;

import com.elementals.ability.air.AirFx;
import com.elementals.bending.BendingAttachments;
import com.elementals.bending.BendingStyle;
import com.elementals.chi.Chi;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Glider Staff: a wooden staff that opens into a glider, like Aang's. Every airbender gets one when they choose air.
 * For an airbender holding it: press space while falling to glide like with an elytra, space while gliding for a
 * boost (chi and a cooldown), and its hits reach further and hit everyone in a narrow cone in front with extra
 * knockback but low damage. For anyone else it's just a stick. See docs/Items/Glider Staff.md.
 */
public class GliderStaffItem extends Item {
	/** Boost: chi, cooldown (ticks) and how hard it pushes (suggested). */
	public static final float BOOST_CHI = 40; // very expensive (2026-12-11, was 10)
	public static final int BOOST_COOLDOWN = 3 * 20;
	/** The boost at bender level 10; it grows with your bender level (about 0.8 times at level 1, 1.3 times at 50). */
	private static final double BOOST_SPEED = 1.1, MAX_SPEED = 2.6;
	private static final int BOOST_BASE_LEVEL = 10;
	/** Weapon: half a heart, 6 blocks reach, how close to the air's path it hits, knockback, and the time between swings (a sword's). */
	private static final float HIT_DAMAGE = 1;
	private static final double HIT_REACH = 6, HIT_HALF_WIDTH = 0.75, HIT_PUSH = 1.0, HIT_LIFT = 0.35;
	private static final int SWING_TICKS = 12;

	private static final Map<UUID, Integer> LAST_SWING = new HashMap<>();
	/** A sword's attack speed for an airbender holding the staff, so the attack-charge indicator shows when the next hit is ready. */
	private static final net.minecraft.resources.Identifier SWORD_SPEED = com.elementals.Elementals.id("glider_staff_attack_speed");

	public static void init() {
		// No offhand while gliding on the staff (both sides, so the client doesn't even try).
		net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register((player, level, hand) ->
				blocksOffhand(player, hand) ? net.minecraft.world.InteractionResult.FAIL : net.minecraft.world.InteractionResult.PASS);
		net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, level, hand, hit) ->
				blocksOffhand(player, hand) ? net.minecraft.world.InteractionResult.FAIL : net.minecraft.world.InteractionResult.PASS);
		net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
				blocksOffhand(player, hand) ? net.minecraft.world.InteractionResult.FAIL : net.minecraft.world.InteractionResult.PASS);
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				var speed = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED);
				if (speed == null) continue;
				boolean staff = p.getMainHandItem().getItem() instanceof GliderStaffItem && isAirbender(p);
				if (staff && !speed.hasModifier(SWORD_SPEED)) {
					speed.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(SWORD_SPEED, -2.4,
							net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
				} else if (!staff && speed.hasModifier(SWORD_SPEED)) {
					speed.removeModifier(SWORD_SPEED);
				}
			}
		});
	}

	public GliderStaffItem(Properties properties) {
		super(properties);
	}

	public static boolean isAirbender(Player player) {
		return BendingAttachments.get(player).style().equals(Optional.of(BendingStyle.AIR));
	}

	/** The staff in the main hand (it only works there), or an empty stack. */
	public static ItemStack heldStaff(Player player) {
		ItemStack stack = player.getMainHandItem();
		return stack.getItem() instanceof GliderStaffItem ? stack : ItemStack.EMPTY;
	}

	/** True while gliding on the staff: the offhand can't be used then (no fireworks, eating or shield). */
	public static boolean blocksOffhand(Player player, InteractionHand hand) {
		return hand == InteractionHand.OFF_HAND && player.isFallFlying() && !heldStaff(player).isEmpty() && isAirbender(player);
	}

	/** True if this player may glide with a staff: an airbender holding one in the main hand. */
	public static boolean canGlide(Player player) {
		return !heldStaff(player).isEmpty() && isAirbender(player);
	}

	/** Gives the staff to a new airbender, unless they already have one. */
	public static void giveIfMissing(ServerPlayer player) {
		if (player.getInventory().contains(s -> s.getItem() instanceof GliderStaffItem)) return;
		ModItems.give(player, new ItemStack(ModItems.GLIDER_STAFF));
	}

	/** Space while gliding: a gust pushes you forward where you look. Costs chi and has a cooldown. */
	public static void boost(ServerPlayer player) {
		ItemStack staff = heldStaff(player);
		if (!player.isFallFlying() || staff.isEmpty() || !isAirbender(player) || player.getCooldowns().isOnCooldown(staff)) return;
		if (!Chi.tryUse(player, BOOST_CHI)) {
			player.sendOverlayMessage(Component.translatable("message.elementals.not_enough_chi"));
			return;
		}
		Vec3 look = player.getLookAngle();
		int benderLevel = com.elementals.bending.AbilityLevels.benderLevel(com.elementals.bending.BendingAttachments.get(player));
		double k = com.elementals.bending.AbilityLevels.size(benderLevel) / com.elementals.bending.AbilityLevels.size(BOOST_BASE_LEVEL);
		Vec3 v = player.getDeltaMovement().add(look.scale(BOOST_SPEED * k));
		if (v.length() > MAX_SPEED * k) v = v.normalize().scale(MAX_SPEED * k);
		player.setDeltaMovement(v);
		com.elementals.air.Motion.sync(player);
		player.getCooldowns().addCooldown(staff, BOOST_COOLDOWN);
		Vec3 behind = player.position().add(0, 0.5, 0);
		AirFx.streak(player.level(), behind.add(look.scale(1.5)), behind.subtract(look.scale(4)), 0.3f);
	}

	/**
	 * An airbender swings the staff (left click, hitting something or not): everyone in a narrow cone in front, up to
	 * the staff's reach, is hit with low damage and extra knockback, drawn as air bent from the staff.
	 */
	public static void swing(ServerPlayer player) {
		if (!(player.getMainHandItem().getItem() instanceof GliderStaffItem) || !isAirbender(player)) return;
		ServerLevel level = player.level();
		int now = level.getServer().getTickCount();
		Integer last = LAST_SWING.get(player.getUUID());
		if (last != null && now - last < SWING_TICKS) return;
		LAST_SWING.put(player.getUUID(), now);

		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		Vec3 end = eye.add(look.scale(HIT_REACH));
		double nearest = HIT_REACH;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(HIT_REACH + 1),
				e -> e != player && e.isAlive() && !e.isSpectator() && !e.isAlliedTo(player))) {
			// Hit if any part of it is within the air's width of its path (not only its middle: small mobs like pigs).
			Optional<Vec3> touch = e.getBoundingBox().inflate(HIT_HALF_WIDTH).clip(eye, end);
			if (touch.isEmpty() && !e.getBoundingBox().inflate(HIT_HALF_WIDTH).contains(eye)) continue;
			Vec3 c = e.getBoundingBox().getCenter();
			if (level.clip(new ClipContext(eye, c, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS) continue;
			if (com.elementals.entity.AttackBlocker.frontHit(level, eye, c).isPresent()) continue;
			double d = touch.map(t -> t.distanceTo(eye)).orElse(0.0);
			if (d < nearest) nearest = d;
			e.hurtServer(level, player.damageSources().playerAttack(player), HIT_DAMAGE);
			AirFx.burst(level, e.getBoundingBox().getCenter(), 0.6f);
			Vec3 away = com.elementals.ability.water.WaterFx.flat(look, player);
			e.push(away.x * HIT_PUSH, HIT_LIFT, away.z * HIT_PUSH);
			com.elementals.air.Motion.sync(e);
		}
		// The air flies along where you aim (a little below your eyes) and stops at the first thing it hits.
		AirFx.play(level, com.elementals.air.AirFxKind.STREAK, eye.add(look.scale(0.8)).add(0, -0.15, 0),
				eye.add(look.scale(Math.max(1, nearest + 0.3))).add(0, -0.15, 0), 0.12f);
		AirFx.whoosh(level, eye, 1.5f);
	}
}
