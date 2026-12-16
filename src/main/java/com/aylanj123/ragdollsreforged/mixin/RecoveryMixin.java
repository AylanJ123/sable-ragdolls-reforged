package com.aylanj123.ragdollsreforged.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(targets = "dev.leo.sableplayerragdoll.mob.MobRagdollSourceRecovery", remap = false)
public abstract class RecoveryMixin {
    @WrapMethod(method = "active(Lnet/minecraft/world/entity/LivingEntity;)Z")
    private static boolean hasSession(LivingEntity entity, Operation<Boolean> original) {
        // Ordinary collisions should never create persistent data or an empty recovery tag.
        CompoundTag data = ((EntityAccess) entity).reforgedExistingData();
        return data != null && data.contains("sable_player_ragdoll_mob_recovery", CompoundTag.TAG_COMPOUND)
                && original.call(entity);
    }
}
