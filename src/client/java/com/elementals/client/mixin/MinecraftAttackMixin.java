package com.elementals.client.mixin;

import com.elementals.client.ClientBending;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * While a sequence is typed, left click fires it instead of hitting or mining.
 * Holding left click doesn't mine either, until the button is released after firing.
 * See docs/Mechanics/Controls.md "Fire it".
 */
@Mixin(Minecraft.class)
public abstract class MinecraftAttackMixin {
	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void elementals$fireInsteadOfAttack(CallbackInfoReturnable<Boolean> cir) {
		if (ClientBending.onAttackClick()) cir.setReturnValue(false);
	}

	// With your own wall up, right click freezes it or calls it back instead of using an item.
	@Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
	private void elementals$toggleIceInsteadOfUse(CallbackInfo ci) {
		if (ClientBending.onUseClick()) ci.cancel();
	}

	@Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
	private void elementals$noMiningWhileBending(boolean down, CallbackInfo ci) {
		if (ClientBending.blocksMining()) {
			Minecraft client = (Minecraft) (Object) this;
			if (client.gameMode != null) client.gameMode.stopDestroyBlock();
			ci.cancel();
		}
	}
}
