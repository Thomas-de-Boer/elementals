package com.elementals.mixin;

import com.elementals.item.GliderStaffItem;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Gliding with the Glider Staff: an airbender holding one can glide like with an elytra (space while falling).
 * The staff isn't a vanilla glider, so it isn't worn down and the elytra check is skipped for it.
 * See docs/Items/Glider Staff.md.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityGlideMixin {
	@Shadow
	protected abstract boolean canGlide();

	@Inject(method = "canGlide", at = @At("RETURN"), cancellable = true)
	private void elementals$glideWithStaff(CallbackInfoReturnable<Boolean> cir) {
		if (cir.getReturnValue() || !((Object) this instanceof Player player)) return;
		if (player.getAbilities().flying || player.onGround() || player.isPassenger() || player.hasEffect(MobEffects.LEVITATION)) return;
		if (GliderStaffItem.canGlide(player)) cir.setReturnValue(true);
	}

	/** Gliding on the staff alone: vanilla would try to wear down a glider item that isn't there. */
	@Inject(method = "updateFallFlying", at = @At("HEAD"), cancellable = true)
	private void elementals$staffGlide(CallbackInfo ci) {
		if (!((Object) this instanceof Player player) || !GliderStaffItem.canGlide(player)) return;
		for (EquipmentSlot slot : EquipmentSlot.VALUES) {
			if (LivingEntity.canGlideUsing(player.getItemBySlot(slot), slot)) return; // a real elytra: vanilla does it
		}
		player.checkFallDistanceAccumulation();
		if (!player.level().isClientSide() && !canGlide()) player.stopFallFlying();
		ci.cancel();
	}
}
