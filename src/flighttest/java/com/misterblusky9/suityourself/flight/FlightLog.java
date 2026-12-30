package com.misterblusky9.suityourself.flight;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Locale;

public final class FlightLog {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static Path folder() {
        return FMLPaths.GAMEDIR.get().resolve("flight");
    }

    static void reset() {
        try {
            Path folder = folder();
            Files.createDirectories(folder);
            try (var files = Files.list(folder)) {
                for (Path file : files.toList()) Files.deleteIfExists(file);
            }
            Files.writeString(folder.resolve("summary.txt"), "", StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.warn("Could not reset flight log folder", e);
        }
    }

    static synchronized void summary(String line) {
        LOGGER.info("[flight] {}", line);
        try {
            Files.writeString(folder().resolve("summary.txt"), line + System.lineSeparator(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            LOGGER.warn("Could not write flight summary", e);
        }
    }

    static void csv(String name, List<FlightRig.Sample> samples) {
        StringBuilder out = new StringBuilder(
                "tick,x,y,z,vx,vy,vz,speed_mps,climb_mps,pitch,payload,change,external,gliding,forward,inert\n");
        for (FlightRig.Sample s : samples) {
            out.append(String.format(Locale.ROOT, "%d,%.4f,%.4f,%.4f,%.5f,%.5f,%.5f,%.3f,%.3f,%.1f,%b,%.5f,%.5f,%b,%.5f,%.6f%n",
                    s.tick(), s.x(), s.y(), s.z(), s.vx(), s.vy(), s.vz(), s.speed() * 20.0, s.vy() * 20.0, s.pitch(),
                    s.payload(), s.change(), s.external(), s.gliding(), s.forward(), s.inert()));
        }
        try {
            Files.writeString(folder().resolve(name + ".csv"), out.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.warn("Could not write flight csv {}", name, e);
        }
    }

    private FlightLog() {}
}
