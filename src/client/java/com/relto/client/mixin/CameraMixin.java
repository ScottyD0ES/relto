package com.relto.client.mixin;

import com.relto.client.ClientAgeTracker;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Adds subtle Riven earthquake screen tremor shake when an Age is Strained, Fracturing, or Collapsing!
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
	@ModifyVariable(method = "setRotation", at = @At("HEAD"), argsOnly = true, index = 1)
	private float relto$shakeYaw(float yRot) {
		float tremor = ClientAgeTracker.getTremorStrength();
		if (tremor <= 0.01f) return yRot;
		long t = ClientAgeTracker.getAnimTicks();
		return yRot + (float) Math.sin(t * 2.7) * tremor * 1.15f;
	}

	@ModifyVariable(method = "setRotation", at = @At("HEAD"), argsOnly = true, index = 2)
	private float relto$shakePitch(float xRot) {
		float tremor = ClientAgeTracker.getTremorStrength();
		if (tremor <= 0.01f) return xRot;
		long t = ClientAgeTracker.getAnimTicks();
		return xRot + (float) Math.cos(t * 3.3) * tremor * 0.85f;
	}
}
