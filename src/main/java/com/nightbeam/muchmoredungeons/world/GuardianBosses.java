package com.nightbeam.muchmoredungeons.world;

import com.nightbeam.muchmoredungeons.dungeon.Dungeon;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.BossEvent.BossBarOverlay;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/**
 * Boss bars and themed powers for the guardians. A guardian shows a boss bar to players within
 * {@link #BAR_RANGE} blocks and, every {@link #POWER_INTERVAL} ticks, uses its structure's power on nearby
 * players (darkness in the Abyssal Halls, frost in the Rimefrost Vaults, and so on).
 */
public final class GuardianBosses {
    private static final double BAR_RANGE = 48.0;
    private static final double POWER_RANGE = 10.0;
    private static final int POWER_INTERVAL = 40;
    private static final Map<UUID, Fight> FIGHTS = new HashMap<>();

    private record Power(Holder<MobEffect> effect, int duration, int amplifier, boolean self, boolean ignite,
                         BossBarColor color) {
    }

    private static final Map<String, Power> POWERS = Map.ofEntries(
            Map.entry("outdoor_villa", new Power(MobEffects.SPEED, 100, 1, true, false, BossBarColor.YELLOW)),
            Map.entry("tower_dungeon", new Power(MobEffects.BLINDNESS, 60, 0, false, false, BossBarColor.YELLOW)),
            Map.entry("dungeon_t2", new Power(MobEffects.STRENGTH, 100, 0, true, false, BossBarColor.RED)),
            Map.entry("soulfire_crypt", new Power(MobEffects.WEAKNESS, 80, 0, false, true, BossBarColor.PURPLE)),
            Map.entry("catacombs", new Power(MobEffects.WITHER, 60, 0, false, false, BossBarColor.RED)),
            Map.entry("deepslate_halls", new Power(MobEffects.DARKNESS, 100, 0, false, false, BossBarColor.PURPLE)),
            Map.entry("frost_vaults", new Power(MobEffects.SLOWNESS, 60, 1, false, false, BossBarColor.RED)),
            Map.entry("nether_bastille", new Power(MobEffects.WEAKNESS, 80, 0, false, true, BossBarColor.PURPLE)),
            Map.entry("overgrown_warrens", new Power(MobEffects.POISON, 60, 0, false, false, BossBarColor.RED)),
            Map.entry("sandstone_tomb", new Power(MobEffects.HUNGER, 100, 0, false, false, BossBarColor.RED)));

    private GuardianBosses() {
    }

    private static final class Fight {
        private final ServerBossEvent bar;
        private final ServerLevel level;
        private final String id;

        private Fight(ServerBossEvent bar, ServerLevel level, String id) {
            this.bar = bar;
            this.level = level;
            this.id = id;
        }
    }

    /** Called for every entity that joins a level: starts a boss fight for a guardian. */
    public static void onEntityLoad(Entity entity) {
        if (!(entity instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)) {
            return;
        }
        String id = guardianId(mob);
        if (id == null || FIGHTS.containsKey(mob.getUUID())) {
            return;
        }
        Power power = POWERS.get(id);
        ServerBossEvent bar = new ServerBossEvent(mob.getUUID(), mob.getName(),
                power == null ? BossBarColor.RED : power.color(), BossBarOverlay.PROGRESS);
        bar.setDarkenScreen(true);
        bar.setProgress(health(mob));
        FIGHTS.put(mob.getUUID(), new Fight(bar, level, id));
    }

    /** Every server tick: keeps the bars on nearby players and fires the guardians' powers. */
    public static void tick() {
        if (FIGHTS.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, Fight>> entries = FIGHTS.entrySet().iterator();
        while (entries.hasNext()) {
            Map.Entry<UUID, Fight> entry = entries.next();
            Fight fight = entry.getValue();
            Entity entity = fight.level.getEntity(entry.getKey());
            if (!(entity instanceof LivingEntity mob) || !mob.isAlive()) {
                fight.bar.removeAllPlayers();
                entries.remove();
                continue;
            }
            fight.bar.setProgress(health(mob));
            for (ServerPlayer player : List.copyOf(fight.level.players())) {
                if (player.distanceToSqr(mob) <= BAR_RANGE * BAR_RANGE) {
                    fight.bar.addPlayer(player);
                } else {
                    fight.bar.removePlayer(player);
                }
            }
            if (mob.tickCount % POWER_INTERVAL == 0) {
                apply(mob, fight.level, POWERS.get(fight.id));
            }
        }
    }

    /** Stops every fight, e.g. when the server shuts down. */
    public static void clear() {
        FIGHTS.values().forEach(fight -> fight.bar.removeAllPlayers());
        FIGHTS.clear();
    }

    private static float health(LivingEntity mob) {
        return Math.max(0.0F, Math.min(1.0F, mob.getHealth() / mob.getMaxHealth()));
    }

    private static void apply(LivingEntity mob, ServerLevel level, Power power) {
        if (power == null) {
            return;
        }
        if (power.self()) {
            mob.addEffect(new MobEffectInstance(power.effect(), power.duration(), power.amplifier(), false, true, true));
            return;
        }
        for (ServerPlayer player : List.copyOf(level.players())) {
            if (player.distanceToSqr(mob) > POWER_RANGE * POWER_RANGE || player.isCreative() || player.isSpectator()) {
                continue;
            }
            player.addEffect(new MobEffectInstance(power.effect(), power.duration(), power.amplifier(), false, true, true));
            if (power.ignite()) {
                player.igniteForSeconds(3.0F);
            }
        }
    }

    /** The dungeon id of a guardian, from its {@code muchmoredungeons.guardian.<id>} tag, or null when not a guardian. */
    private static String guardianId(Entity entity) {
        String prefix = Guardians.TAG + ".";
        for (String tag : entity.entityTags()) {
            if (tag.startsWith(prefix)) {
                return tag.substring(prefix.length());
            }
        }
        return null;
    }
}
