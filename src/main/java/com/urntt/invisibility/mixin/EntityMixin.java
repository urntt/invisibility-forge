package com.urntt.invisibility.mixin;

import com.urntt.invisibility.render.RenderScope;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Answers the invisibility checks of the entity being drawn as the mod decided ({@link RenderScope}). Vanilla's
 * renderers read invisibility only through these two methods, so they then draw the entity as they would draw a
 * visible entity or an invisible teammate. Outside the scope, both methods stay vanilla.
 */
@Mixin(Entity.class)
public abstract class EntityMixin {
	@Inject(method = "isInvisible", at = @At("HEAD"), cancellable = true)
	private void invisibility$drawOpaque(final CallbackInfoReturnable<Boolean> callback) {
		if (RenderScope.drawsOpaque((Entity) (Object) this)) {
			callback.setReturnValue(false);
		}
	}

	@Inject(method = "isInvisibleToPlayer", at = @At("HEAD"), cancellable = true)
	private void invisibility$showToPlayer(final EntityPlayer player, final CallbackInfoReturnable<Boolean> callback) {
		if (RenderScope.showsToPlayer((Entity) (Object) this)) {
			callback.setReturnValue(false);
		}
	}
}
