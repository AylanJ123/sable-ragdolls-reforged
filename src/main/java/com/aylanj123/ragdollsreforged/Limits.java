package com.aylanj123.ragdollsreforged;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class Limits {
    private static final ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
    static final Limits player = new Limits("perPlayer", 1);
    static final Limits global = new Limits("global", 16);

    final ModConfigSpec.IntValue active, corpses, nearby, starts, parts, explosion, pending;

    private Limits(String section, int scale) {
        builder.comment(scale == 1 ? "Charged to the player responsible, or the nearest observer if unknown."
                : "Shared across all players and dimensions. Set independently of per-player limits.").push(section);
        active = limit("activeMobs", 16 * scale, "Simultaneous living mob ragdolls. Players and corpses have separate limits.");
        corpses = limit("corpses", 6 * scale, "Keep this many corpses. Remove distant bodies first, then older ones.");
        nearby = limit("nearbyMobs", 20 * scale, "Living mobs active or requested within one chunk, including diagonals.");
        starts = limit("startsPerTick", 6 * scale, "New bodies per server tick. Extra replies wait for the next tick.");
        parts = limit("partsPerTick", 64 * scale, "Physics parts assembled per tick. Large models can use simplified geometry.");
        explosion = limit("mobsPerExplosion", 12 * scale, "Additional mobs still take normal damage and knockback.");
        pending = limit("pendingRequests", 64 * scale, "Maximum number waiting for a model or a free tick.");
        builder.pop();
    }

    private static ModConfigSpec.IntValue limit(String key, int value, String comment) {
        return builder.comment(comment).defineInRange(key, value, 1, 65536);
    }

    public static final ModConfigSpec.DoubleValue damageChance = builder.comment("Ragdoll Reactions chance after a qualifying mob hit. Zero disables it, 1 always triggers.")
            .defineInRange("mobDamageChance", 0.3, 0.0, 1.0);
    static final ModConfigSpec.IntValue packed = builder.comment("Living ragdolls and pending requests within packedRadius, shared by everyone. Other mobs keep normal knockback.")
            .defineInRange("packedMobs", 5, 1, 256);
    static final ModConfigSpec.IntValue packedRadius = builder.comment("Radius in blocks around each mob. A smaller radius lets more nearby mobs ragdoll at once.")
            .defineInRange("packedRadius", 6, 1, 256);
    static final ModConfigSpec.IntValue recovery = builder.comment("Stand living mobs back up after this many ticks or the equivalent real time, whichever comes first.")
            .defineInRange("maxLivingTicks", 100, 20, 12000);
    static final ModConfigSpec.IntValue timeout = builder.comment("Wait for a model in ticks or the equivalent real time, whichever comes first. Ask another viewer halfway through.")
            .defineInRange("modelTimeoutTicks", 40, 4, 40);
    static final ModConfigSpec.IntValue slowTick = builder.comment("Halve new work above this average tick length in milliseconds. Skip new bodies above twice this value. Zero disables throttling.")
            .defineInRange("slowTickMillis", 65, 0, 1000);
    static final ModConfigSpec.IntValue lifetime = builder.comment("Lifetime in ticks for decorative mobs requested without a duration. Zero keeps them permanent.")
            .defineInRange("defaultMoblessLifetime", 1200, 0, 72000);
    static final ModConfigSpec.BooleanValue simplify = builder.comment("Use fewer parts for complex models that exceed the configured budget.")
            .define("simplifyModels", true);
    public static final ModConfigSpec.BooleanValue debug = builder.comment("Log a summary of skipped and simplified models once per minute.")
            .define("diagnostics", false);
    private static final ModConfigSpec spec = builder.build();

    public static void register(ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, spec, "sable-ragdoll-limits-server.toml");
    }
}
