package net.tapacywka.teyvatcartographia.map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** World folder names: safe short names stay stable; normalized and long names cannot collide. */
class WorldIdTest {
    private static final String START = "My very long world name that goes on and on past every reasonable length and then some more";
    private static final String LONG_A = START + ", part one";
    private static final String LONG_B = START + ", part two";

    @Test
    void recreatedSaveDoesNotInheritTilesOrMarkers(@TempDir Path root) throws IOException {
        Path save = Files.createDirectory(root.resolve("New World"));
        Path maps = root.resolve("teyvatcartographia");
        Path first = maps.resolve(WorldId.saveFolder(save));
        Files.createDirectories(first.resolve("minecraft_overworld"));
        Files.writeString(first.resolve("minecraft_overworld/tile"), "old");
        Files.writeString(first.resolve("markers.json"), "old");
        assertEquals(first, maps.resolve(WorldId.saveFolder(save)));

        Files.delete(save.resolve("teyvatcartographia.uuid"));
        Files.delete(save);
        Files.createDirectory(save);
        Path second = maps.resolve(WorldId.saveFolder(save));
        assertNotEquals(first, second);
        assertFalse(Files.exists(second));
        assertEquals(second, maps.resolve(WorldId.saveFolder(save)));
        assertEquals("old", Files.readString(first.resolve("markers.json")));
        assertEquals("old", Files.readString(first.resolve("minecraft_overworld/tile")));
    }

    @Test
    void renamingSaveKeepsMap(@TempDir Path root) throws IOException {
        Path save = Files.createDirectory(root.resolve("New World"));
        String id = WorldId.saveFolder(save);
        assertTrue(id.startsWith("save_"));
        assertEquals(id, WorldId.saveFolder(Files.move(save, root.resolve("Renamed"))));
    }

    @Test
    void safeShortNamesStayAsBefore() {
        assertEquals("new_world", WorldId.folderName("new_world"));
        assertEquals("play.example.org_25565", WorldId.folderName("play.example.org_25565"));
        assertEquals(WorldId.folderName("new_world"), WorldId.folderName("new_world"));
    }

    @Test
    void namesThatNormalizeToTheSameFolderGetDistinctIds() {
        assertEquals(WorldId.sanitize("New World"), WorldId.sanitize("New_World"));
        assertNotEquals(WorldId.folderName("New World"), WorldId.folderName("New_World"));
        assertNotEquals(WorldId.folderName("New World"), WorldId.folderName("new_world"));
        assertTrue(WorldId.folderName("New World").startsWith("new_world_"));
    }

    @Test
    void longNamesThatBeginAlikeGetFoldersOfTheirOwn() {
        assertEquals(WorldId.sanitize(LONG_A), WorldId.sanitize(LONG_B), "before: one folder for both");
        String a = WorldId.folderName(LONG_A), b = WorldId.folderName(LONG_B);
        assertNotEquals(a, b);
        assertEquals(80, a.length());
        assertTrue(a.startsWith(WorldId.sanitize(LONG_A).substring(0, 63)), "keeps the start of the name");
        assertEquals(a, WorldId.folderName(LONG_A), "the same every time");
    }

    @Test
    void theOldFolderOfALongNameIsTakenOver(@TempDir Path root) throws IOException {
        String old = "sp_" + WorldId.sanitize(LONG_A), id = "sp_" + WorldId.folderName(LONG_A);
        Files.createDirectories(root.resolve(old).resolve("minecraft_overworld"));
        Files.writeString(root.resolve(old).resolve("markers.json"), "{}");
        WorldId.takeOldFolder(root, old, id);
        assertTrue(Files.exists(root.resolve(id).resolve("markers.json")), "the map and the pins come along");
        assertFalse(Files.exists(root.resolve(old)));
    }

    @Test
    void theOldFolderOfANormalizedNameIsTakenOver(@TempDir Path root) throws IOException {
        String old = "sp_" + WorldId.sanitize("New World");
        String id = "sp_" + WorldId.folderName("New World");
        Files.createDirectories(root.resolve(old));
        Files.writeString(root.resolve(old).resolve("markers.json"), "{}");
        WorldId.takeOldFolder(root, old, id);
        assertTrue(Files.exists(root.resolve(id).resolve("markers.json")), "legacy map and markers are preserved");
        assertFalse(Files.exists(root.resolve(old)));
    }

    @Test
    void aFolderAlreadyThereIsNotReplaced(@TempDir Path root) throws IOException {
        String old = "sp_" + WorldId.sanitize(LONG_A), id = "sp_" + WorldId.folderName(LONG_A);
        Files.createDirectories(root.resolve(old));
        Files.createDirectories(root.resolve(id));
        Files.writeString(root.resolve(id).resolve("markers.json"), "mine");
        WorldId.takeOldFolder(root, old, id);
        assertEquals("mine", Files.readString(root.resolve(id).resolve("markers.json")));
        assertTrue(Files.exists(root.resolve(old)), "the old one stays as it was");
        WorldId.takeOldFolder(root, "sp_none", "sp_other");
        assertFalse(Files.exists(root.resolve("sp_other")), "no old folder: nothing made");
    }
}
