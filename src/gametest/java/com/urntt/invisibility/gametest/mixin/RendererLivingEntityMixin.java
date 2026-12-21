package com.urntt.invisibility.gametest.mixin;

import com.urntt.invisibility.gametest.RenderRecorder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Records, for the game test, how the renderer draws each living entity: its body as {@code renderModel} decides
 * from the entity's invisibility checks, and whether it draws the name tag, as the renderer's own
 * {@code canRenderName} decides. Both run while the mod's render scope holds the entity, so they see what vanilla's
 * drawing code sees.
 */
@Mixin(RendererLivingEntity.class)
public abstract class RendererLivingEntityMixin<T extends EntityLivingBase> {
	@Shadow
	protected abstract boolean canRenderName(T entity);

	@Inject(method = "renderModel", at = @At("HEAD"))
	private void invisibilityGametest$recordBody(final T entity, final float limbSwing, final float limbSwingAmount,
			final float ageInTicks, final float netHeadYaw, final float headPitch, final float scale,
			final CallbackInfo callback) {
		// The same checks renderModel makes, in the same order.
		boolean visible = !entity.isInvisible();
		boolean translucent = !visible && !entity.isInvisibleToPlayer(Minecraft.getMinecraft().thePlayer);
		RenderRecorder.recordBody(entity, visible, translucent);
	}

	@Inject(method = "renderName(Lnet/minecraft/entity/EntityLivingBase;DDD)V", at = @At("HEAD"))
	private void invisibilityGametest$recordNameTag(final T entity, final double x, final double y, final double z,
			final CallbackInfo callback) {
		RenderRecorder.recordNameTag(entity, this.canRenderName(entity));
	}
}
