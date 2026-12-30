package com.misterblusky9.suityourself.flight;

import com.misterblusky9.pym.api.Hosted;
import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.build.CarriedBuilds;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.holding.SubLevelHoldingChunkMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3dc;

import java.lang.reflect.Method;

@GameTestHolder("suityourself_flight")
@PrefixGameTestTemplate(false)
public final class WornUnloadTests {
    private static final Bone SPOT = Bone.CHEST_BACK_CENTRE_2;
    private static final Suit HARNESS = Suit.of("worn_unload", Suit.mount(SPOT, Suit.Part.BLOCK, 1));

    @GameTest(template = "empty", timeoutTicks = 200, batch = "worn_unload")
    public static void wornBuildStaysWhenItsChunkUnloads(GameTestHelper helper) {
        var host = FlightRig.mannequin(helper, HARNESS);
        ServerPlayer[] wearer = new ServerPlayer[1];
        helper.onEachTick(() -> {
            if (wearer[0] != null) wear(wearer[0]);
        });
        helper.startSequence().thenExecuteAfter(3, () -> {
            BuildHostBlockEntity.Site site = host.sites().stream().filter(s -> s.bone() == SPOT).findFirst().orElseThrow();
            BlockPos base = BuildSites.dummyOrigin(BuildSites.live(site.hat()), SPOT, site.offset()).relative(Direction.SOUTH);
            helper.getLevel().setBlock(base, Blocks.STONE.defaultBlockState(), 3);
        }).thenExecuteAfter(10, () ->
                wearer[0] = FlightRig.wearer(helper, host.items().extractItem(1, 1, false), "worn_unload")
        ).thenExecuteAfter(20, () -> {
            ServerSubLevel build = CarriedBuilds.worn(wearer[0]).getFirst();
            helper.assertTrue(Hosted.isRoot(build), "the worn build is not hosted");
            Vector3dc at = build.logicalPose().position();
            ChunkPos chunk = new ChunkPos(BlockPos.containing(at.x(), at.y(), at.z()));
            SubLevelHoldingChunkMap storage =
                    ((ServerSubLevelContainer) SubLevelContainer.getContainer(helper.getLevel())).getHoldingChunkMap();
            hold(storage, chunk);
            storage.updateChunkStatus(chunk, false);
            storage.processChanges();
            boolean held = storage.getHoldingSubLevel(build.getUniqueId()) != null;
            boolean removed = build.isRemoved();
            wear(wearer[0]);
            storage.updateChunkStatus(chunk, true);
            storage.processChanges();
            helper.assertTrue(!held && !removed, "Sable put a worn build away with its chunk");
            helper.assertTrue(CarriedBuilds.worn(wearer[0]).getFirst() == build, "the worn build was reopened");
        }).thenSucceed();
    }

    private static void wear(ServerPlayer wearer) {
        CarriedBuilds.onPlayerTick(new PlayerTickEvent.Post(wearer));
    }

    private static void hold(SubLevelHoldingChunkMap storage, ChunkPos chunk) {
        try {
            Method open = SubLevelHoldingChunkMap.class.getDeclaredMethod("getOrLoadHoldingChunk", ChunkPos.class, boolean.class);
            open.setAccessible(true);
            open.invoke(storage, chunk, true);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
