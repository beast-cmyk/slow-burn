package com.slowburn.world;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.slowburn.Conf;
import com.slowburn.Reg;
import com.slowburn.SlowBurn;
import com.slowburn.love.Bond;
import com.slowburn.love.Days;
import com.slowburn.love.Duo;
import com.slowburn.love.Hearts;
import com.slowburn.love.Talk;
import com.slowburn.love.Two;
import com.slowburn.person.Person;
import com.slowburn.person.Who;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Arrays;

/** What the game tells the mod about, on the server's side. */
@Mod.EventBusSubscriber(modid = SlowBurn.ID)
public final class Events {
    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) {
            return;
        }
        ServerLevel over = e.getServer().overworld();
        Town.of(over).build(over);
        Town.of(over).grow(over);
        Street.tick(over);
        Street.lifts(over);
        if (over.getGameTime() % 200 == 0) {
            Town.of(over).mend(over);
        }
        Talk.tick();
        Duo.tick();
        Two.tick();
        Days.tick(e.getServer());
        if (over.getGameTime() % 600 == 0) {
            Town.of(over).count(over);
        }
    }

    /** Nothing gets at anybody while they're being held. */
    @SubscribeEvent
    public static void struck(net.minecraftforge.event.entity.living.LivingAttackEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && Duo.busy(p) && !e.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent e) {
        Talk.clear();
        Duo.clear();
        Two.clear();
        Days.clear();
        com.slowburn.love.Mind.clear();
        Chatter.clear();
    }

    @SubscribeEvent
    public static void in(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            Hearts.Heart h = Hearts.of(p);
            if (!h.letter && Conf.LETTER.get()) {
                h.letter = true;
                p.getInventory().add(new ItemStack(Reg.LETTER.get()));
            }
            h.back();
            h.shown(p, p);
            Town t = Town.of(p.server.overworld());
            if (t.built && !t.city && !t.growing && Conf.CITY.get()) {
                p.sendSystemMessage(net.minecraft.network.chat.Component.translatable("slowburn.city.offer").withStyle(net.minecraft.network.chat.Style.EMPTY.withColor(0xFFD28A)).append(net.minecraft.network.chat.Component.translatable("slowburn.city.go").withStyle(net.minecraft.network.chat.Style.EMPTY.withColor(0xFF8FB0).withUnderlined(true).withClickEvent(new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.RUN_COMMAND, "/slowburn city")))));
            }
        }
    }

    /** The streets are well lit, and nothing with too many teeth is welcome in them. */
    @SubscribeEvent
    public static void spawn(net.minecraftforge.event.entity.living.MobSpawnEvent.PositionCheck e) {
        if (e.getEntity() instanceof net.minecraft.world.entity.monster.Enemy && (e.getSpawnType() == net.minecraft.world.entity.MobSpawnType.NATURAL || e.getSpawnType() == net.minecraft.world.entity.MobSpawnType.PATROL) && e.getEntity().level() instanceof ServerLevel l && l.dimension() == Level.OVERWORLD && Town.of(l).covers(e.getX(), e.getZ())) {
            e.setResult(net.minecraftforge.eventbus.api.Event.Result.DENY);
        }
    }

    @SubscribeEvent
    public static void out(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            Hearts.of(p).seen = System.currentTimeMillis();
            Talk.leave(p);
            com.slowburn.love.Mind.forget(p);
            com.slowburn.love.Duo.watches(p, false);
        }
    }

    @SubscribeEvent
    public static void seen(PlayerEvent.StartTracking e) {
        if (e.getTarget() instanceof ServerPlayer o && e.getEntity() instanceof ServerPlayer p) {
            Hearts.of(o).shown(o, p);
        }
    }

    @SubscribeEvent
    public static void touch(PlayerInteractEvent.EntityInteract e) {
        if (e.getHand() == InteractionHand.MAIN_HAND && e.getEntity() instanceof ServerPlayer p && e.getTarget() instanceof ServerPlayer o && p.isShiftKeyDown() && (p.getMainHandItem().isEmpty() || p.getMainHandItem().is(Reg.RING.get()))) {
            if (Two.begin(p, o)) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
            }
        }
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("slowburn").then(Commands.literal("say").then(Commands.argument("n", IntegerArgumentType.integer(1, 9)).executes(c -> {
            Talk.pick(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "n"));
            return 1;
        }))).then(Commands.literal("go").executes(c -> {
            LetterItem.go(c.getSource().getPlayerOrException());
            return 1;
        })).then(Commands.literal("city").requires(s -> s.hasPermission(2) || !s.getServer().isDedicatedServer()).executes(c -> {
            ServerPlayer p = c.getSource().getPlayerOrException();
            Town t = Town.of(p.server.overworld());
            String s = !t.built ? "slowburn.city.none" : t.city ? "slowburn.city.done" : "slowburn.city.begin";
            if (t.built && !t.city) {
                t.growing = true;
                t.setDirty();
            }
            p.sendSystemMessage(net.minecraft.network.chat.Component.translatable(s).withStyle(net.minecraft.network.chat.Style.EMPTY.withColor(0xFFD28A)));
            return 1;
        })).then(Commands.literal("leave").executes(c -> {
            Talk.leave(c.getSource().getPlayerOrException());
            return 1;
        })).then(Commands.literal("love").requires(s -> s.hasPermission(2)).then(Commands.argument("who", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(Who.values()).map(Who::id), b)).then(Commands.argument("much", IntegerArgumentType.integer(0, 1000)).executes(c -> {
            Who w = Who.named(StringArgumentType.getString(c, "who"));
            if (w == null) {
                return 0;
            }
            Bond b = Hearts.of(c.getSource().getPlayerOrException()).with(w);
            b.love = 0;
            if (!b.together()) {
                b.state = Bond.State.STRANGER;
            }
            b.love(Math.min(IntegerArgumentType.getInteger(c, "much"), 299));
            b.love(IntegerArgumentType.getInteger(c, "much") - b.love);
            b.heat = b.love / 10;
            return 1;
        })))).then(Commands.literal("find").then(Commands.argument("who", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(Who.values()).map(Who::id), b)).executes(c -> {
            Who w = Who.named(StringArgumentType.getString(c, "who"));
            ServerPlayer p = c.getSource().getPlayerOrException();
            Person f = w == null ? null : Town.find(p.serverLevel(), w);
            if (f == null) {
                return 0;
            }
            p.sendSystemMessage(net.minecraft.network.chat.Component.translatable("slowburn.find", w.first(), (int) f.getX(), (int) f.getY(), (int) f.getZ(), (int) f.distanceTo(p)));
            return 1;
        }))));
    }

    private Events() {
    }
}
