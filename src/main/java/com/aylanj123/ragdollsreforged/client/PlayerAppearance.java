package com.aylanj123.ragdollsreforged.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.leo.sableplayerragdoll.block.entity.RagdollPartBlockEntity.BodyPart;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.PlayerModelPart;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;

public final class PlayerAppearance {
    private static final Map<AbstractClientPlayer, PlayerAppearance> players = new WeakHashMap<>();
    private final Layer head = new Layer(m -> m.head, m -> m.hat, PlayerModelPart.HAT);
    private final Layer torso = new Layer(m -> m.body, m -> m.jacket, PlayerModelPart.JACKET);
    private final Layer leftArm = new Layer(m -> m.leftArm, m -> m.leftSleeve, PlayerModelPart.LEFT_SLEEVE);
    private final Layer rightArm = new Layer(m -> m.rightArm, m -> m.rightSleeve, PlayerModelPart.RIGHT_SLEEVE);
    private final Layer leftLeg = new Layer(m -> m.leftLeg, m -> m.leftPants, PlayerModelPart.LEFT_PANTS_LEG);
    private final Layer rightLeg = new Layer(m -> m.rightLeg, m -> m.rightPants, PlayerModelPart.RIGHT_PANTS_LEG);
    private final Layer[] layers = {head, torso, leftArm, rightArm, leftLeg, rightLeg};
    private PlayerModel<?> lastModel;

    public static void remember(AbstractClientPlayer player, PlayerModel<?> model) {
        PlayerAppearance look = players.computeIfAbsent(player, ignored -> new PlayerAppearance());
        look.lastModel = model;
        for (Layer layer : look.layers) {
            layer.skin.read(layer.base.apply(model));
            layer.clothing.read(layer.wear.apply(model));
        }
    }

    public static void render(AbstractClientPlayer player, BodyPart part, PlayerModel<?> model, PlayerModel<?> doll,
                              PoseStack pose, VertexConsumer vertices, int light, int overlay) {
        PlayerAppearance look = players.computeIfAbsent(player, ignored -> new PlayerAppearance());
        Layer layer = switch (part) {
            case HEAD -> look.head;
            case TORSO -> look.torso;
            case LEFT_ARM -> look.leftArm;
            case RIGHT_ARM -> look.rightArm;
            case LEFT_LEG -> look.leftLeg;
            case RIGHT_LEG -> look.rightLeg;
        };
        // A first-person player may never have been drawn before falling over.
        boolean known = look.lastModel == model;
        layer.skin.draw(layer.base.apply(model), layer.base.apply(doll), known, pose, vertices, light, overlay);
        if (known || player.isModelPartShown(layer.option))
            layer.clothing.draw(layer.wear.apply(model), layer.wear.apply(doll), known, pose, vertices, light, overlay);
    }

    private record Layer(Function<PlayerModel<?>, ModelPart> base, Function<PlayerModel<?>, ModelPart> wear,
                         PlayerModelPart option, Appearance skin, Appearance clothing) {
        Layer(Function<PlayerModel<?>, ModelPart> base, Function<PlayerModel<?>, ModelPart> wear, PlayerModelPart option) {
            this(base, wear, option, new Appearance(), new Appearance());
        }
    }

    private static final class Appearance {
        private float x, y, z;
        private boolean visible, skipDraw;

        void read(ModelPart part) {
            x = part.xScale;
            y = part.yScale;
            z = part.zScale;
            visible = part.visible;
            skipDraw = part.skipDraw;
        }

        void draw(ModelPart part, ModelPart anchor, boolean known, PoseStack pose, VertexConsumer vertices, int light, int overlay) {
            if (known && !visible) return;
            var previous = part.storePose();
            float oldX = part.xScale, oldY = part.yScale, oldZ = part.zScale;
            boolean wasVisible = part.visible, wasHidden = part.skipDraw;
            try {
                // Sable supplies the rotation and pivot. The player's own mesh supplies the geometry.
                part.copyFrom(anchor);
                part.visible = true;
                part.skipDraw = known && skipDraw;
                if (known) {
                    part.xScale = x;
                    part.yScale = y;
                    part.zScale = z;
                }
                part.render(pose, vertices, light, overlay);
            } finally {
                part.loadPose(previous);
                part.xScale = oldX;
                part.yScale = oldY;
                part.zScale = oldZ;
                part.visible = wasVisible;
                part.skipDraw = wasHidden;
            }
        }
    }
}
