package com.misterblusky9.suityourself.flight;

import com.misterblusky9.suityourself.client.IconBox;
import dev.ryanhcode.sable.companion.math.Pose3d;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;

@GameTestHolder("suityourself_flight")
@PrefixGameTestTemplate(false)
public final class IconBoxTests {
    private static final double[] WHOLE = {0, 0, 0, 8, 2, 1};
    private static final double[] BODY = {0, 0, 0, 3, 2, 1};

    @GameTest(template = "empty")
    public static void assemblingKeepsTheIconWhereItIs(GameTestHelper helper) {
        IconBox icon = new IconBox();
        icon.settle(WHOLE.clone(), 0);
        for (int tick = 1; tick < 5; tick++)
            helper.assertTrue(Arrays.equals(icon.settle(BODY.clone(), tick), WHOLE), "the icon moved before the part arrived");
        Pose3d rest = new Pose3d();
        rest.rotationPoint().set(1002.5, 51.0, 1000.5);
        rest.position().set(5.5, 1.0, 0.5);
        double[] assembled = BODY.clone();
        IconBox.include(assembled, rest, new double[] {1000, 50, 1000, 1005, 52, 1001});
        helper.assertTrue(Arrays.equals(assembled, WHOLE), "body and part cover " + Arrays.toString(assembled));
        for (int tick = 5; tick < 600; tick++)
            helper.assertTrue(Arrays.equals(icon.settle(assembled.clone(), tick), WHOLE), "the icon moved while assembled");
        for (int tick = 600; tick < 1200; tick++)
            helper.assertTrue(Arrays.equals(icon.settle((tick % 60 < 30 ? BODY : WHOLE).clone(), tick), WHOLE),
                    "the icon moved while cycling at " + tick);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void removedBlocksRefitTheIconLater(GameTestHelper helper) {
        IconBox icon = new IconBox();
        icon.settle(BODY.clone(), 0);
        helper.assertTrue(Arrays.equals(icon.settle(WHOLE.clone(), 1), WHOLE), "growth shows at once");
        double[] shown = WHOLE;
        for (int tick = 2; tick <= 250; tick++) shown = icon.settle(BODY.clone(), tick);
        helper.assertTrue(Arrays.equals(shown, BODY), "the icon never refitted: " + Arrays.toString(shown));
        helper.succeed();
    }

    private IconBoxTests() {}
}
