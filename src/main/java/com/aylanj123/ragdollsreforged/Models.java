package com.aylanj123.ragdollsreforged;

import dev.leo.sableplayerragdoll.mob.block.MobPartRole;
import dev.leo.sableplayerragdoll.mob.network.MobRagdollSpawnPacket;
import dev.leo.sableplayerragdoll.mob.network.MobRagdollSpawnPacket.Part;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.List;

public final class Models {
    private static Part trim(Part part, boolean simple) {
        var names = part.keepPartNames();
        var quads = part.quads();
        if (!simple && names.size() <= 64 && quads.size() <= 128) return part;
        return new Part(part.role(), part.partName(), simple ? List.of() : names.subList(0, Math.min(names.size(), 64)),
                part.texture(), part.parentName(), simple ? null : part.variantData(), part.baby(), part.renderScale(),
                part.xOffset(), part.yOffset(), part.zOffset(), part.pivotX(), part.pivotY(), part.pivotZ(),
                part.rotQx(), part.rotQy(), part.rotQz(), part.rotQw(),
                part.renderQx(), part.renderQy(), part.renderQz(), part.renderQw(),
                part.xSize(), part.ySize(), part.zSize(), simple ? List.of() : quads.subList(0, Math.min(quads.size(), 128)));
    }

    public static MobRagdollSpawnPacket prepare(MobRagdollSpawnPacket packet) {
        if (packet.parts().size() > 64) return simplify(packet, 6);
        List<Part> parts = new ArrayList<>(packet.parts().size());
        int quads = 0;
        for (Part part : packet.parts()) {
            Part bounded = trim(part, false);
            quads += bounded.quads().size();
            if (quads > 320) return simplify(packet, 6);
            parts.add(bounded);
        }
        return new MobRagdollSpawnPacket(packet.entityId(), packet.entityType(), packet.bodyYaw(), parts);
    }

    public static MobRagdollSpawnPacket simplify(MobRagdollSpawnPacket packet, int limit) {
        // Keep the root even when it appears after the limbs in a custom model.
        List<Part> parts = new ArrayList<>();
        Part root = null;
        for (Part part : packet.parts()) {
            if (part.role() == MobPartRole.TORSO) {
                root = part;
                parts.add(trim(part, true));
                break;
            }
        }
        for (Part part : packet.parts()) {
            if (parts.size() == limit) break;
            if (part != root) parts.add(trim(part, true));
        }
        return new MobRagdollSpawnPacket(packet.entityId(), packet.entityType(), packet.bodyYaw(), parts);
    }

    static boolean valid(LivingEntity mob, MobRagdollSpawnPacket packet) {
        if (packet.parts().isEmpty() || !Float.isFinite(packet.bodyYaw())
                || !BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString().equals(packet.entityType())) return false;
        for (Part part : packet.parts()) {
            if (!bounded(part.xSize()) || !bounded(part.ySize()) || !bounded(part.zSize())
                    || !bounded(part.xOffset()) || !bounded(part.yOffset()) || !bounded(part.zOffset())
                    || !bounded(part.pivotX()) || !bounded(part.pivotY()) || !bounded(part.pivotZ())
                    || !bounded(part.renderScale()) || !bounded(part.rotQx()) || !bounded(part.rotQy())
                    || !bounded(part.rotQz()) || !bounded(part.rotQw()) || !bounded(part.renderQx())
                    || !bounded(part.renderQy()) || !bounded(part.renderQz()) || !bounded(part.renderQw())) return false;
        }
        return true;
    }

    private static boolean bounded(float value) {
        return Math.abs(value) <= 64;
    }
}
