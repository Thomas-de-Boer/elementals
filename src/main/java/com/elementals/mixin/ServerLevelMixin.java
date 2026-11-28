package com.elementals.mixin;

import com.elementals.chi.Chi;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sleeping through the night refills chi to full. See docs/Mechanics/Chi.md. */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
	@Inject(method = "wakeUpAllPlayers", at = @At("HEAD"))
	private void elementals$refillChi(CallbackInfo ci) {
		for (ServerPlayer player : ((ServerLevel) (Object) this).players()) {
			if (player.isSleeping()) Chi.fill(player);
		}
	}
}
