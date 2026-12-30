package yousef.fpshud;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import org.geysermc.cumulus.form.CustomForm;
import org.geysermc.geyser.GeyserImpl;
import org.geysermc.geyser.registry.Registries;
import org.geysermc.geyser.session.GeyserSession;
import org.geysermc.geyser.shaded.org.cloudburstmc.protocol.bedrock.packet.ServerboundDiagnosticsPacket;
import org.geysermc.geyser.translator.protocol.PacketTranslator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import yousef.hudshare.TurnAll;

/**
 * Shows Bedrock players their FPS. The game itself reports it to the server while "Enable Client Diagnostics" is on in
 * its Creator settings. Geyser ignores those reports, so this reads them. /fpshud turns the line on or
 * off per player, and /fpshud custom picks what is in it.
 */
public final class BedrockFpsHud implements ModInitializer {
    private static final Logger LOG = LoggerFactory.getLogger("Bedrock FPS HUD");
    private final Map<UUID, Channel> channels = new HashMap<>();
    private final Map<GeyserSession, FpsLog> logs = new ConcurrentHashMap<>();
    private final Map<UUID, Choice> choices = new HashMap<>();
    /** Players waiting for the menu, with the ticks left. The chat screen has to close first. */
    private final Map<UUID, Integer> opening = new HashMap<>();
    private Path file;
    private boolean broken;

    @Override
    public void onInitialize() {
        BedrockPack.register(LOG);
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> dispatcher.register(
            Commands.literal("fpshud")
                .executes(context -> set(context, !choice(context.getSource().getPlayerOrException().getUUID()).on()))
                .then(Commands.literal("custom").executes(this::customize))
                .then(Commands.literal("cus").executes(this::customize))
                .then(Commands.literal("on").executes(context -> set(context, true)))
                .then(Commands.literal("off").executes(context -> set(context, false)))));
        TurnAll.add("fps", id -> choice(id).on(), (id, on) -> change(id, on && choice(id).nothing() ? Choice.DEFAULT : choice(id).withOn(on)));
        ServerLifecycleEvents.SERVER_STARTING.register(this::load);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> server.execute(() -> {
            opening.remove(handler.player.getUUID());
            Channel channel = channels.remove(handler.player.getUUID());
            if (channel != null) {
                logs.remove(channel.session);
            }
        }));
        ServerTickEvents.END_SERVER_TICK.register(this::tick);
    }

    private void tick(MinecraftServer server) {
        if (broken) {
            return;
        }
        try {
            GeyserImpl geyser = GeyserImpl.getInstance();
            if (geyser == null) {
                return;
            }
            listen();
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                UUID id = player.getUUID();
                GeyserSession session = geyser.connectionByUuid(id);
                if (session == null) {
                    continue; // Java player
                }
                Channel channel = channels.get(id);
                if (channel == null || channel.session != session) {
                    if (channel != null) {
                        logs.remove(channel.session);
                    }
                    channel = new Channel(session);
                    channels.put(id, channel);
                }
                Channel target = channel;
                FpsLog log = logs.computeIfAbsent(session, k -> new FpsLog());
                Choice choice = choice(id);
                session.ensureInEventLoop(() -> target.tick(place(log.line(choice, System.nanoTime()), choice.right(), target.minimapSide())));
                Integer left = opening.computeIfPresent(id, (k, ticks) -> ticks - 1);
                if (left != null && left <= 0) {
                    opening.remove(id);
                    menu(server, session, id);
                }
            }
        } catch (LinkageError e) {
            broken = true;
            LOG.error("This Geyser version changed something the FPS HUD needs, so it is off", e);
        }
    }

    /** Adds "S" for the right side or "Q" for the left, and "R" to leave room for a minimap above it. */
    private static String place(String line, boolean right, char minimapSide) {
        if (line.equals(FpsLog.NOTHING)) {
            return line;
        }
        return line + (right ? "S" : "Q") + (minimapSide == (right ? 'R' : 'L') ? "R" : "");
    }

    /** Geyser has nothing registered for these reports, so this doesn't replace anything. */
    private void listen() {
        if (Registries.BEDROCK_PACKET_TRANSLATORS.get(ServerboundDiagnosticsPacket.class) != null) {
            return;
        }
        Registries.BEDROCK_PACKET_TRANSLATORS.register(ServerboundDiagnosticsPacket.class, new PacketTranslator<ServerboundDiagnosticsPacket>() {
            @Override
            public void translate(GeyserSession session, ServerboundDiagnosticsPacket packet) {
                FpsLog log = logs.get(session);
                if (log != null) {
                    log.add(packet.getAvgFps(), System.nanoTime());
                }
            }
        });
    }

    private int set(CommandContext<CommandSourceStack> context, boolean on) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        if (!channels.containsKey(player.getUUID())) {
            context.getSource().sendFailure(Component.literal("This FPS line is for Bedrock players."));
            return 0;
        }
        Choice old = choice(player.getUUID());
        // Turning it on with everything unticked would still show nothing
        change(player.getUUID(), on && old.nothing() ? Choice.DEFAULT : old.withOn(on));
        FpsLog log = logs.get(channels.get(player.getUUID()).session);
        int reports = log == null ? 0 : log.received();
        if (on && log != null) {
            log.test(System.nanoTime());
        }
        LOG.info("{} turned the FPS line {}. Reports from their game so far: {}", player.getGameProfile().name(), on ? "on" : "off", reports);
        context.getSource().sendSuccess(() -> Component.literal(!on ? "FPS off." : reports > 0
            ? "FPS on. Your game has sent " + reports + " FPS reports. /fpshud custom changes what it shows."
            : "FPS on, but your game hasn't sent any FPS reports. Turn on Enable Client Diagnostics in Settings > Creator, then close the game completely and open it again."), false);
        return 1;
    }

    private int customize(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        if (!channels.containsKey(player.getUUID())) {
            context.getSource().sendFailure(Component.literal("This FPS line is for Bedrock players."));
            return 0;
        }
        opening.put(player.getUUID(), 5);
        return 1;
    }

    private void menu(MinecraftServer server, GeyserSession session, UUID id) {
        Choice old = choice(id);
        session.sendForm(CustomForm.builder().title("FPS line")
            .dropdown("Where to show it", old.right() ? 1 : 0, "Left", "Right")
            .toggle("FPS now", old.now())
            .toggle("Average", old.average())
            .toggle("1% low", old.low1())
            .toggle("0.1% low", old.low01())
            .validResultHandler(response -> {
                Choice picked = new Choice(true, response.asToggle(1), response.asToggle(2), response.asToggle(3), response.asToggle(4),
                    response.asDropdown(0) == 1);
                // Answers arrive on Geyser's thread
                server.execute(() -> change(id, picked.nothing() ? picked.withOn(false) : picked));
            }).build());
    }

    private Choice choice(UUID id) {
        return choices.getOrDefault(id, Choice.DEFAULT);
    }

    private void change(UUID id, Choice choice) {
        if (!choice.equals(choices.put(id, choice))) {
            save();
        }
    }

    private void load(MinecraftServer server) {
        choices.clear();
        Path world = server.getWorldPath(LevelResource.ROOT);
        file = world.resolve("bedrock-fpshud.txt");
        // Version 1.0 only remembered who had turned it off
        Path old = world.resolve("bedrock-fpshud-off.txt");
        Path from = Files.exists(file) ? file : old;
        if (!Files.exists(from)) {
            return;
        }
        try {
            for (String line : Files.readAllLines(from)) {
                String[] parts = line.trim().split(" ");
                try {
                    if (parts.length >= 3) { // the side came later
                        choices.put(UUID.fromString(parts[0]), Choice.read(parts[1], parts[2], parts.length > 3 && parts[3].equals("right")));
                    } else if (!line.isBlank()) {
                        choices.put(UUID.fromString(parts[0]), Choice.DEFAULT.withOn(false));
                    }
                } catch (IllegalArgumentException e) {
                    LOG.warn("Skipping a line I can't read: {}", line);
                }
            }
        } catch (IOException e) {
            LOG.error("Could not read {}", from, e);
        }
    }

    private void save() {
        try {
            Path temp = file.resolveSibling("bedrock-fpshud.txt.tmp");
            Files.write(temp, choices.entrySet().stream().map(e -> e.getKey() + " " + e.getValue().write()).sorted().toList());
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            LOG.error("Could not save {}", file, e);
        }
    }
}
