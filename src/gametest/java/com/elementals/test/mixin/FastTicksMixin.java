package com.elementals.test.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Tests only: the client normally never ticks faster than 20 per second, even with a faster /tick rate, and the test
 * framework keeps the server in step with the client. This lets the client follow the server's tick rate, so the
 * tests run faster. The checks count ticks, not seconds, so they work the same. Not part of the mod itself.
 */
@Mixin(Minecraft.class)
public abstract class FastTicksMixin {
	@Inject(method = "getTickTargetMillis", at = @At("RETURN"), cancellable = true)
	private void elementals$followServerTickRate(float defaultTickTargetMillis, CallbackInfoReturnable<Float> cir) {
		Minecraft mc = (Minecraft) (Object) this;
		if (mc.level != null && mc.level.tickRateManager().runsNormally()) {
			cir.setReturnValue(mc.level.tickRateManager().millisecondsPerTick());
		}
	}
}
