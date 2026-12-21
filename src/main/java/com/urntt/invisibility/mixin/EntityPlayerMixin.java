package com.urntt.invisibility.mixin;

import com.urntt.invisibility.render.RenderScope;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Players override {@code isInvisibleToPlayer} with the team rules for friendly invisibles and do not call
 * {@link EntityMixin}'s version, so their override answers for the entity being drawn in the same way.
 */
@Mixin(EntityPlayer.class)
public abstract class EntityPlayerMixin {
	@Inject(method = "isInvisibleToPlayer", at = @At("HEAD"), cancellable = true)
	private void invisibility$showToPlayer(final EntityPlayer player, final CallbackInfoReturnable<Boolean> callback) {
		if (RenderScope.showsToPlayer((EntityPlayer) (Object) this)) {
			callback.setReturnValue(false);
		}
	}
}
