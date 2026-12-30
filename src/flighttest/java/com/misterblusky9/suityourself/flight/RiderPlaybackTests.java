package com.misterblusky9.suityourself.flight;

import com.misterblusky9.suityourself.client.RiderPlayback;
import dev.ryanhcode.sable.companion.math.Pose3d;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;

@GameTestHolder("suityourself_flight")
@PrefixGameTestTemplate(false)
public final class RiderPlaybackTests {
    @GameTest(template = "empty")
    public static void movedCentreOfMassDoesNotMoveThePart(GameTestHelper helper) {
        Pose3d before = new Pose3d();
        before.orientation().rotateY(0.7);
        before.rotationPoint().set(100.0, 60.0, 100.0);
        before.position().set(5.0, 6.0, 7.0);
        Pose3d after = new Pose3d(before);
        after.rotationPoint().set(103.0, 60.5, 98.0);
        after.position().set(before.transformPosition(new Vector3d(after.rotationPoint())));
        RiderPlayback playback = new RiderPlayback();
        playback.push(10, 10.0, before);
        playback.push(11, 11.0, after);
        Vector3d block = new Vector3d(101.5, 61.5, 99.5);
        Vector3d home = before.transformPosition(new Vector3d(block));
        double worst = 0.0;
        for (double clock = 11.0; clock <= 14.0; clock += 0.05)
            worst = Math.max(worst, playback.at(clock, before).transformPosition(new Vector3d(block)).distance(home));
        FlightLog.summary("[playback] still block moved " + worst);
        helper.assertTrue(worst < 1.0E-6, "a still part moved " + worst + " blocks while its centre of mass changed");
        helper.succeed();
    }

    private RiderPlaybackTests() {}
}
