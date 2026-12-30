package com.misterblusky9.suityourself.flight;

import com.misterblusky9.suityourself.network.HardPointPushPayload;
import net.minecraft.gametest.framework.GameTestAssertException;

import java.util.List;
import java.util.Locale;

public record FlightResult(Suit suit, FlightRig.Plan plan, List<FlightRig.Sample> samples, int landed) {
    private static final double GRAVITY = 0.08;

    private List<FlightRig.Sample> tail(int count) {
        return samples.subList(Math.max(0, samples.size() - count), samples.size());
    }

    private List<FlightRig.Sample> steady() {
        return tail(Math.max(1, Math.min(60, samples.size() / 3)));
    }

    public double steadySpeed() {
        return steady().stream().mapToDouble(FlightRig.Sample::speed).average().orElse(0.0) * 20.0;
    }

    public double steadyClimb() {
        return steady().stream().mapToDouble(FlightRig.Sample::vy).average().orElse(0.0) * 20.0;
    }

    public int timeTo90() {
        double target = 0.9 * steadySpeed() / 20.0;
        for (FlightRig.Sample s : samples) if (s.speed() >= target) return s.tick();
        return -1;
    }

    public double maxChange() {
        return samples.stream().mapToDouble(FlightRig.Sample::change).max().orElse(0.0);
    }

    public int pinned() {
        int pinned = 0;
        for (FlightRig.Sample s : tail(100)) if (s.change() >= HardPointPushPayload.MAX_CHANGE * 0.999) pinned++;
        return pinned;
    }

    public int flips() {
        List<FlightRig.Sample> tail = tail(101);
        int flips = 0;
        double previous = 0.0;
        for (int i = 1; i < tail.size(); i++) {
            double delta = tail.get(i).speed() - tail.get(i - 1).speed();
            if (Math.abs(delta) < 0.02) continue;
            if (previous != 0.0 && Math.signum(delta) != Math.signum(previous)) flips++;
            previous = delta;
        }
        return flips;
    }

    public double swing() {
        List<FlightRig.Sample> tail = tail(60);
        double min = Double.MAX_VALUE;
        double max = -Double.MAX_VALUE;
        for (FlightRig.Sample s : tail) {
            min = Math.min(min, s.speed());
            max = Math.max(max, s.speed());
        }
        return tail.isEmpty() ? 0.0 : (max - min) * 20.0;
    }

    public double maxExternal() {
        return samples.stream().mapToDouble(FlightRig.Sample::external).max().orElse(0.0);
    }

    public double maxInert() {
        return samples.stream().mapToDouble(FlightRig.Sample::inert).max().orElse(0.0);
    }

    public double earlyForward() {
        return samples.stream().limit(40).filter(FlightRig.Sample::payload)
                .mapToDouble(FlightRig.Sample::forward).average().orElse(0.0) * 400.0;
    }

    public int payloads() {
        return (int) samples.stream().filter(FlightRig.Sample::payload).count();
    }

    public double heightChange() {
        return samples.isEmpty() ? 0.0 : samples.getLast().y() - FlightRig.ALTITUDE;
    }

    public double distance() {
        if (samples.isEmpty()) return 0.0;
        FlightRig.Sample first = samples.getFirst();
        FlightRig.Sample last = samples.getLast();
        return Math.hypot(last.x() - first.x(), last.z() - first.z());
    }

    public double glideRatio() {
        double lost = -heightChange();
        return lost > 1e-6 ? distance() / lost : Double.POSITIVE_INFINITY;
    }

    public double maxEnergyGain() {
        double worst = 0.0;
        for (int i = 1; i < samples.size(); i++) {
            FlightRig.Sample a = samples.get(i - 1);
            FlightRig.Sample b = samples.get(i);
            double before = 0.5 * a.speed() * a.speed() + GRAVITY * a.y();
            double after = 0.5 * b.speed() * b.speed() + GRAVITY * b.y();
            worst = Math.max(worst, after - before);
        }
        return worst;
    }

    public boolean finite() {
        for (FlightRig.Sample s : samples)
            if (!Double.isFinite(s.x()) || !Double.isFinite(s.y()) || !Double.isFinite(s.z())
                    || !Double.isFinite(s.vx()) || !Double.isFinite(s.vy()) || !Double.isFinite(s.vz())) return false;
        return true;
    }

    public String describe() {
        return String.format(Locale.ROOT,
                "%-28s suit=%-16s ticks=%3d landed=%4d payloads=%3d | speed %6.2f m/s climb %+6.2f m/s t90 %3d"
                        + " | height %+7.2f dist %7.2f ratio %6.2f | maxChange %.3f pinned %3d flips %2d swing %5.2f"
                        + " | forward %+6.2f m/s/s external %.4f inert %.5f energyGain %.5f",
                plan.name(), suit.name(), samples.size(), landed, payloads(), steadySpeed(), steadyClimb(), timeTo90(),
                heightChange(), distance(), glideRatio(), maxChange(), pinned(), flips(), swing(),
                earlyForward(), maxExternal(), maxInert(), maxEnergyGain());
    }

    public FlightResult expect(boolean ok, String message) {
        if (!ok) throw new GameTestAssertException(plan.name() + ": " + message + " -- " + describe());
        return this;
    }

    public FlightResult sane() {
        expect(finite(), "position or velocity went non-finite");
        expect(samples.size() >= Math.min(plan.ticks(), 20), "flight ended after " + samples.size() + " ticks");
        return this;
    }
}
