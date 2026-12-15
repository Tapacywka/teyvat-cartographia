package net.tapacywka.teyvatcartographia.map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.world.level.storage.LevelResource;
import net.tapacywka.teyvatcartographia.TeyvatCartographia;
import net.tapacywka.teyvatcartographia.platform.Platform;

import java.io.IOException;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.UUID;

/** Identifies the current world/server so map data and markers are stored per world. */
public final class WorldId {
    private WorldId() {}

    /** The longest folder name; a longer or normalized name gets a 64-bit hash of the whole name. */
    private static final int MAX = 80, HASH = 16;
    /** The world whose old folder was last looked for ({@link #takeOldFolder}), so that happens once per world. */
    private static String checked;
    private static WeakReference<IntegratedServer> lastServer = new WeakReference<>(null);
    private static String saveId;

    public static Path root() {
        return Platform.get().gameDir().resolve("teyvatcartographia");
    }

    /** Stable folder name for the world the client is currently in, or {@code null} if not in a world. */
    public static String current() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        IntegratedServer server = mc.getSingleplayerServer();
        if (server != null) return singleplayer(server);
        ServerData data = mc.getCurrentServer();
        if (data == null) return "unknown";
        String prefix = data.isRealm() ? "realm_" : "mp_";
        String raw = data.ip;
        String id = prefix + folderName(raw);
        if (!id.equals(checked)) {
            checked = id;
            String old = prefix + sanitize(raw);
            if (!old.equals(id)) takeOldFolder(root(), old, id);
        }
        return id;
    }

    private static synchronized String singleplayer(IntegratedServer server) {
        if (lastServer.get() != server) {
            try {
                saveId = saveFolder(server.getWorldPath(LevelResource.ROOT));
            } catch (IOException | IllegalArgumentException | SecurityException e) {
                saveId = "save_" + UUID.randomUUID();
                TeyvatCartographia.LOGGER.warn("Cannot load the save ID. Using a session-only map {}", saveId, e);
            }
            lastServer = new WeakReference<>(server);
        }
        return saveId;
    }

    // Keep the ID with the save. Legacy sp_ folders have no proof of ownership.
    static String saveFolder(Path save) throws IOException {
        Path file = save.resolve(TeyvatCartographia.MOD_ID + ".uuid");
        if (Files.notExists(file)) {
            try {
                Files.writeString(file, UUID.randomUUID().toString(), StandardOpenOption.CREATE_NEW);
            } catch (FileAlreadyExistsException ignored) {
                // Another opener created the ID first.
            }
        }
        String value = Files.readString(file).trim();
        UUID id = UUID.fromString(value);
        if (!id.toString().equalsIgnoreCase(value)) throw new IOException("Invalid save ID in " + file);
        return "save_" + id;
    }

    /**
     * A world's folder name. Names that need normalization (case folding or replacing characters) get a hash suffix:
     * e.g. "New World" and "New_World" both clean to "new_world", but must not share map data. Long names are shortened
     * and hashed too. Names already safe as folder names keep their old path for backwards compatibility.
     */
    public static String folderName(String s) {
        String r = clean(s);
        if (r.length() <= MAX && s.equals(r)) return r;
        String hash = UUID.nameUUIDFromBytes(s.getBytes(StandardCharsets.UTF_8)).toString().replace("-", "").substring(0, HASH);
        int prefixLength = MAX - HASH - 1;
        return r.substring(0, Math.min(r.length(), prefixLength)) + "_" + hash;
    }

    /** {@link #folderName} as before 1.5.1, cut at {@link #MAX} (still the dimensions' folders: none is that long). */
    public static String sanitize(String s) {
        String r = clean(s);
        return r.length() > MAX ? r.substring(0, MAX) : r;
    }

    private static String clean(String s) {
        String r = s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_");
        return r.isEmpty() ? "_" : r;
    }

    /**
     * A world whose old folder name was normalized or shortened gets its own folder the first time, unless that one is
     * there already. Two worlds that shared the old normalized name: the first opened takes it, as the old folder
     * contains no information that can identify which world originally owned it.
     */
    static void takeOldFolder(Path root, String old, String id) {
        Path from = root.resolve(old), to = root.resolve(id);
        if (Files.exists(to) || !Files.isDirectory(from)) return;
        try {
            Files.move(from, to);
            TeyvatCartographia.LOGGER.info("Teyvat Cartographia: the map folder {} is now {}", old, id);
        } catch (IOException e) {
            TeyvatCartographia.LOGGER.warn("Could not move the map folder {} to {}", old, id, e);
        }
    }
}
