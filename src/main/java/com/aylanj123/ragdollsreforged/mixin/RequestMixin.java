package com.aylanj123.ragdollsreforged.mixin;

import dev.leo.sableplayerragdoll.mob.MobRagdollAssembly;
import dev.leo.sableplayerragdoll.mob.api.MobRagdollEndEvent;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.Map;
import java.util.UUID;

@Mixin(value = MobRagdollAssembly.class, remap = false)
public interface RequestMixin {
    @Accessor("PENDING_LAUNCHES")
    static Map<UUID, ?> pending() { throw new AssertionError(); }

    @Accessor("CLIENT_BODY_YAW")
    static Map<UUID, Float> bodyYaw() { throw new AssertionError(); }

    @Invoker("terminate")
    static void finish(ServerLevel level, UUID session, UUID source, MobRagdollEndEvent.Reason reason, boolean discard) {
        throw new AssertionError();
    }
}
