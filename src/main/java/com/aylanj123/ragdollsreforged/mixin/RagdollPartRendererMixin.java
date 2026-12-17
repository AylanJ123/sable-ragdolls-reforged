package com.aylanj123.ragdollsreforged.mixin;

import com.aylanj123.ragdollsreforged.client.PlayerAppearance;
import com.aylanj123.ragdollsreforged.client.PlayerScale;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.leo.sableplayerragdoll.block.entity.RagdollPartBlockEntity;
import dev.leo.sableplayerragdoll.block.entity.RagdollPartBlockEntity.BodyPart;
import dev.leo.sableplayerragdoll.neoforge.client.RagdollPartBlockEntityRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = RagdollPartBlockEntityRenderer.class, remap = false)
public abstract class RagdollPartRendererMixin {
    @Shadow private ResourceLocation currentTexture;

    @Inject(method = "skin", at = @At("HEAD"), cancellable = true)
    private void playerSkin(RagdollPartBlockEntity block, CallbackInfoReturnable<PlayerSkin> callback) {
        if (block.isCorpse() || block.getLevel() == null) return;
        var id = block.skinProfile().getId();
        if (id != null && block.getLevel().getPlayerByUUID(id) instanceof AbstractClientPlayer player)
            callback.setReturnValue(player.getSkin());
    }

    @Inject(method = "render(Ldev/leo/sableplayerragdoll/block/entity/RagdollPartBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V",
            at = @At(value = "INVOKE", target = "Ldev/leo/sableplayerragdoll/neoforge/client/RagdollPartBlockEntityRenderer;positionPart(Ldev/leo/sableplayerragdoll/block/entity/RagdollPartBlockEntity$BodyPart;Lcom/mojang/blaze3d/vertex/PoseStack;)V"))
    private void playerSize(RagdollPartBlockEntity block, float partialTick, PoseStack pose, MultiBufferSource buffers,
                            int light, int overlay, CallbackInfo callback, @Local LivingEntity source) {
        if (!(source instanceof AbstractClientPlayer player)) return;
        var renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player);
        // Some renderers bake clothing and skin changes into a different texture from the profile.
        var texture = renderer.getTextureLocation(player);
        if (texture != null) currentTexture = texture;
        if (renderer instanceof PlayerRendererAccess access)
            PlayerScale.apply(block, player, access, pose, partialTick);
    }

    @WrapOperation(method = "renderLayers", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/PlayerModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;II)V"))
    private void playerMesh(PlayerModel<?> doll, PoseStack pose, VertexConsumer vertices, int light, int overlay,
                            Operation<Void> original, @Local(argsOnly = true) LivingEntity source,
                            @Local(argsOnly = true) BodyPart part) {
        if (source instanceof AbstractClientPlayer player
                && Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRendererAccess access
                && access.reforgedPlayerModel() instanceof PlayerModel<?> model) {
            PlayerAppearance.render(player, part, model, doll, pose, vertices, light, overlay);
        } else {
            original.call(doll, pose, vertices, light, overlay);
        }
    }
}
