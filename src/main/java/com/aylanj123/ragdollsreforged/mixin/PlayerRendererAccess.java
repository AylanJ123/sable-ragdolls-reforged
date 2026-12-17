package com.aylanj123.ragdollsreforged.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LivingEntityRenderer.class)
public interface PlayerRendererAccess {
    // Sable redirects getModel() to the current ragdoll limb while drawing equipment.
    @Accessor("model")
    EntityModel<?> reforgedPlayerModel();

    @Invoker("scale")
    void reforgedScale(LivingEntity player, PoseStack pose, float partialTick);
}
