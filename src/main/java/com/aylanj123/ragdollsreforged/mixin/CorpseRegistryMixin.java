package com.aylanj123.ragdollsreforged.mixin;

import com.aylanj123.ragdollsreforged.Corpses;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;
import java.util.UUID;

@Pseudo
@Mixin(targets = "com.patch.ragdollmobs.CorpseRegistry", remap = false)
public abstract class CorpseRegistryMixin {
    // Ragdoll Mobs keeps ticking impact effects until its own timer expires.
    @ModifyExpressionValue(method = "claim", require = 0, at = @At(value = "FIELD",
            target = "Lcom/patch/ragdollmobs/CorpseRegistry;CORPSES:Ljava/util/Map;"))
    private static Map<UUID, ?> trackDeaths(Map<UUID, ?> corpses) {
        Corpses.trackDeaths(corpses);
        return corpses;
    }
}
