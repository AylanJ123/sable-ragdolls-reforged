package com.aylanj123.ragdollsreforged.mixin;

import com.aylanj123.ragdollsreforged.Limits;
import dev.leo.sableplayerragdoll.neoforge.SablePlayerRagdollNeoForge;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SablePlayerRagdollNeoForge.class, remap = false)
public abstract class ConfigMixin {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void registerLimits(IEventBus bus, ModContainer container, CallbackInfo callback) {
        Limits.register(container);
    }
}
