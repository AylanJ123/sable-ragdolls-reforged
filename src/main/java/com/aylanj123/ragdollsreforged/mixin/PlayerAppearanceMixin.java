package com.aylanj123.ragdollsreforged.mixin;

import com.aylanj123.ragdollsreforged.client.PlayerAppearance;
import dev.leo.sableplayerragdoll.entity.RagdollSeatEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntityRenderer.class)
public abstract class PlayerAppearanceMixin {
    // Capture after animation, before the renderer restores the shared model for the next player.
    @Inject(method = "getRenderType", at = @At("HEAD"))
    private void rememberAppearance(LivingEntity entity, boolean visible, boolean translucent, boolean glowing,
                                    CallbackInfoReturnable<RenderType> callback) {
        if (!(entity instanceof AbstractClientPlayer player) || player.isSpectator()
                || player.getVehicle() instanceof RagdollSeatEntity) return;
        if (((PlayerRendererAccess) this).reforgedPlayerModel() instanceof PlayerModel<?> model)
            PlayerAppearance.remember(player, model);
    }
}
