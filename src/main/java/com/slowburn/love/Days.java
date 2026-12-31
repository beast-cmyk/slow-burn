package com.slowburn.love;

import com.slowburn.Conf;
import com.slowburn.person.Mood;
import com.slowburn.person.Person;
import com.slowburn.person.Who;
import com.slowburn.world.Town;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** What happens by itself as the days go by: breakfast, letters under the door, somebody waiting up for you. */
public final class Days {
    private static final Map<UUID, Integer> WAITED = new HashMap<>();

    public static void tick(MinecraftServer s) {
        ServerLevel level = s.overworld();
        if (level.getGameTime() % 40 != 0 || !Town.of(level).built) {
            return;
        }
        long t = level.getDayTime() % 24000;
        int today = (int) (level.getDayTime() / 24000);
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (p.level() != level || Talk.of(p) != null || Duo.busy(p)) {
                // and then there's some peace for a while
                NEXT.put(p.getUUID(), level.getGameTime() + pause(p));
                continue;
            }
            Hearts.Heart h = Hearts.of(p);
            Who own = h.own();
            if (t < 2500 && h.day != today) {
                h.day = today;
                Gossip.morning(level, p, today);
                morning(level, p, h, own, today);
            } else if (own != null && t > 14200 && t < 22500 && WAITED.getOrDefault(p.getUUID(), -1) != today) {
                Person w = Town.find(level, own);
                if (w != null && h.with(own).state == Bond.State.MARRIED && !w.following() && w.distanceToSqr(p) < 64 && w.hasLineOfSight(p)) {
                    WAITED.put(p.getUUID(), today);
                    Talk.run(p, w, "wait");
                    continue;
                }
            }
            visits(level, p, h, t);
        }
    }

    private static void morning(ServerLevel level, ServerPlayer p, Hearts.Heart h, Who own, int today) {
        if (own != null && h.with(own).state == Bond.State.MARRIED) {
            Person w = Town.find(level, own);
            if (w != null && w.distanceToSqr(p) < 400) {
                Letters.give(p, own, "morning." + (1 + p.getRandom().nextInt(3)));
                net.minecraft.world.item.ItemStack b = Two.item(new String[] { "minecraft:bread", "minecraft:pumpkin_pie", "minecraft:cookie", "minecraft:baked_potato", "minecraft:honey_bottle" }[p.getRandom().nextInt(5)]);
                b.setCount(b.getMaxStackSize() > 1 ? 3 : 1);
                if (!p.getInventory().add(b)) {
                    p.drop(b, false);
                }
                w.feel(Mood.LOVE);
                Talk.run(p, w, "morning");
            }
            return;
        }
        // somebody you left, or who left you, has written it down after all
        for (Who w : Who.values()) {
            Bond b = h.with(w);
            if (b.state == Bond.State.EX && b.since >= 0 && today - b.since >= 1 && b.flags.add("letter.ex")) {
                Letters.give(p, w, "ex");
                Talk.say(p, net.minecraft.network.chat.Component.translatable("slowburn.underdoor").withStyle(Talk.style(Talk.FEEL, true)));
                return;
            }
            if (b.state == Bond.State.CRUSH && b.love >= 360 && b.talkDay < today - 1 && b.flags.add("letter.crush")) {
                Letters.give(p, w, "crush");
                Talk.say(p, net.minecraft.network.chat.Component.translatable("slowburn.underdoor").withStyle(Talk.style(Talk.FEEL, true)));
                return;
            }
        }
    }

    private static final Map<UUID, Long> NEXT = new HashMap<>();
    private static final Map<UUID, Who> LAST = new HashMap<>();

    private static long pause(ServerPlayer p) {
        return (long) (Conf.EVERY.get() * 1200 * (0.6 + p.getRandom().nextFloat() * 0.8));
    }

    /** Now and then somebody comes up to you by themselves. The more they like you, the likelier it's them. */
    private static void visits(ServerLevel level, ServerPlayer p, Hearts.Heart h, long t) {
        long now = level.getGameTime();
        Long next = NEXT.get(p.getUUID());
        if (next == null || next > now + 400000) {
            NEXT.put(p.getUUID(), now + 700 + p.getRandom().nextInt(900));
            return;
        }
        Town town = Town.of(level);
        if (now < next || !Conf.VISITS.get() || p.isSpectator() || p.isSleeping() || p.isPassenger() || !town.covers(p.getX(), p.getZ())) {
            return;
        }
        NEXT.put(p.getUUID(), now + pause(p));
        java.util.List<Person> l = new java.util.ArrayList<>();
        java.util.List<Float> much = new java.util.ArrayList<>();
        float all = 0;
        for (Person w : level.getEntitiesOfClass(Person.class, p.getBoundingBox().inflate(36, 9, 36))) {
            float f = likes(h, w, p);
            if (f > 0) {
                l.add(w);
                much.add(f);
                all += f;
            }
        }
        Person who = null;
        float f = p.getRandom().nextFloat() * all;
        for (int i = 0; i < l.size() && who == null; i++) {
            f -= much.get(i);
            who = f <= 0 || i == l.size() - 1 ? l.get(i) : null;
        }
        // somebody who's in love with you doesn't wait until you happen to pass
        if (t > 1000 && t < 15500 && (who == null || p.getRandom().nextInt(3) == 0)) {
            java.util.List<Who> far = new java.util.ArrayList<>();
            for (Who w : Who.values()) {
                Bond b = h.with(w);
                if (b.together() || b.state == Bond.State.CRUSH || b.love >= 180) {
                    far.add(w);
                }
            }
            if (!far.isEmpty()) {
                Person w = Town.find(level, far.get(p.getRandom().nextInt(far.size())));
                if (w != null && likes(h, w, p) > 0 && (w.distanceToSqr(p) < 900 || nearer(level, p, w))) {
                    who = w;
                }
            }
        }
        if (who != null) {
            LAST.put(p.getUUID(), who.who());
            who.visit(p);
        }
    }

    /** How much somebody would like to come and talk to you. Nothing at all, if they've got something else to do. */
    private static float likes(Hearts.Heart h, Person w, ServerPlayer p) {
        Bond b = h.with(w.who());
        if (b.talkDay < 0 || b.hurt >= 40 || b.state == Bond.State.EX || !w.isAlive() || w.following() || w.seeking() || w.held || Talk.busy(w) || Duo.busy(w) || w.act().equals("one.sleep")) {
            return 0;
        }
        return (b.together() ? 6 : b.state == Bond.State.CRUSH ? 5 : b.love >= 90 ? 3 : 1.2f) * (LAST.get(p.getUUID()) == w.who() ? 0.3f : 1);
    }

    /** Round some corner, where you can't see them yet. */
    private static boolean nearer(ServerLevel level, ServerPlayer p, Person w) {
        net.minecraft.world.phys.Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        for (int i = 0; i < 24; i++) {
            double a = p.getRandom().nextDouble() * Math.PI * 2, d = 14 + p.getRandom().nextInt(12);
            int x = (int) Math.floor(p.getX() + Math.cos(a) * d), z = (int) Math.floor(p.getZ() + Math.sin(a) * d);
            net.minecraft.core.BlockPos g = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new net.minecraft.core.BlockPos(x, 0, z));
            net.minecraft.world.phys.Vec3 at = net.minecraft.world.phys.Vec3.atBottomCenterOf(g);
            if (Math.abs(at.y - p.getY()) > 4 || !level.getFluidState(g.below()).isEmpty() || !level.getBlockState(g).getCollisionShape(level, g).isEmpty()) {
                continue;
            }
            net.minecraft.world.phys.Vec3 head = at.add(0, 1.5, 0);
            boolean behind = head.subtract(eye).normalize().dot(look) < -0.1;
            boolean hidden = level.clip(new net.minecraft.world.level.ClipContext(eye, head, net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getType() != net.minecraft.world.phys.HitResult.Type.MISS;
            if (behind || hidden) {
                w.moveTo(at.x, at.y, at.z, w.getYRot(), 0);
                return true;
            }
        }
        return false;
    }

    public static void clear() {
        NEXT.clear();
        LAST.clear();
        WAITED.clear();
    }

    private Days() {
    }
}
