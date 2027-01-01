package net.tapacywka.teyvatcartographia.render;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.instruction.InvokeInstruction;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** The Fabric mixin of 26.4 draws the world marker after the level's render passes: its target must be in the game. */
class WorldRenderHookTest {
    private static final Path MIXIN = Path.of(System.getProperty("teyvatcartographia.projectDir", ".")).resolveSibling("fabric")
            .resolve("src/mc26.4/java/net/tapacywka/teyvatcartographia/fabric/mixin/GameRendererMixin.java");
    private static final String GAME_RENDERER = "net/minecraft/client/renderer/GameRenderer";

    @Test
    void drawsAfterTheOneLevelRenderCallAndBeforeTheHand() throws IOException {
        assumeTrue("26.4".equals(System.getProperty("teyvatcartographia.sourceVersion")));
        String target = mixinTarget();
        List<String> calls = callsInRenderLevel();
        assertEquals(1, calls.stream().filter(target::equals).count(), "one call to inject after: " + target);
        int hand = -1;
        for (int i = 0; i < calls.size(); i++) if (calls.get(i).startsWith("L" + GAME_RENDERER + ";render3dHud(")) hand = i;
        assertTrue(hand > calls.indexOf(target), "the light is drawn before the hand");
    }

    /** The target as the mixin names it: its string literals joined. */
    private static String mixinTarget() throws IOException {
        String mixin = Files.readString(MIXIN);
        var strings = Pattern.compile("\"([^\"]+)\"").matcher(mixin.substring(mixin.indexOf("target ="), mixin.indexOf("shift =")));
        StringBuilder target = new StringBuilder();
        while (strings.find()) target.append(strings.group(1));
        return target.toString();
    }

    private static List<String> callsInRenderLevel() throws IOException {
        List<String> calls = new ArrayList<>();
        try (var in = WorldRenderHookTest.class.getResourceAsStream("/" + GAME_RENDERER + ".class")) {
            assertNotNull(in, "the game's GameRenderer.class");
            var renderLevel = ClassFile.of().parse(in.readAllBytes()).methods().stream()
                    .filter(m -> m.methodName().equalsString("renderLevel") && m.methodType().equalsString("()V")).findFirst().orElseThrow();
            for (var element : renderLevel.code().orElseThrow()) {
                if (element instanceof InvokeInstruction call) {
                    calls.add("L" + call.owner().asInternalName() + ";" + call.name().stringValue() + call.type().stringValue());
                }
            }
        }
        return calls;
    }
}
