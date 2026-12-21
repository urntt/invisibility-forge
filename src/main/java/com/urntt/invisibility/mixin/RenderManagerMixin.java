package com.urntt.invisibility.mixin;

import com.urntt.invisibility.render.RenderScope;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Puts each entity into the {@link RenderScope} while the renderer draws it: its body, layers, name tag, shadow, and
 * fire. Vanilla's drawing itself is unchanged.
 */
@Mixin(RenderManager.class)
public abstract class RenderManagerMixin {
	@Inject(method = "doRenderEntity", at = @At("HEAD"))
	private void invisibility$enterScope(final Entity entity, final double x, final double y, final double z,
			final float entityYaw, final float partialTicks, final boolean hideDebugBox,
			final CallbackInfoReturnable<Boolean> callback) {
		RenderScope.enter(entity);
	}

	@Inject(method = "doRenderEntity", at = @At("RETURN"))
	private void invisibility$exitScope(final Entity entity, final double x, final double y, final double z,
			final float entityYaw, final float partialTicks, final boolean hideDebugBox,
			final CallbackInfoReturnable<Boolean> callback) {
		RenderScope.exit();
	}
}
