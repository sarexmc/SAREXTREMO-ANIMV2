package com.sarexstudio.anim;

import net.minecraft.entity.LivingEntity;
import java.util.*;

/** Estado y transiciones de cada jugador. */
public final class State {
    private static final Map<LivingEntity, State> ALL = new WeakHashMap<>();

    public static State of(LivingEntity e) {
        return ALL.computeIfAbsent(e, k -> new State());
    }

    private float last = Float.NaN;
    public float clock, speed, run, sneak, sit, sleep, swim, elytra, air, fall, limp;
    public float lean, push, sneakT, phase, punchTime = 10, lastSwing, jumpTime, fallTime, landTime = 10, landPower, airTicks, dt;
    /** Por brazo (0 derecho, 1 izquierdo): pose de objeto suavizada. */
    public final float[][] arm = new float[2][3];
    public final float[] armWeight = new float[2];

    public void update(LivingEntity e, float age, float limbSpeed) {
        float d = Float.isNaN(last) ? 0 : age - last;
        if (d < 0 && d > -1.5f) { dt = 0; return; } // vista de inventario
        dt = Math.max(0, Math.min(d, 3));
        last = age;

        double dy = e.getY() - e.prevY;
        boolean airborne = !e.isOnGround() && !e.isTouchingWater() && !e.isClimbing()
                && !e.hasVehicle() && !e.isFallFlying() && !e.isSleeping();
        if (airborne) {
            airTicks += dt;
        } else {
            if (airTicks > 6) { landTime = 0; landPower = Math.min(1, 0.3f + fallTime); }
            airTicks = 0;
        }
        boolean falling = airborne && dy < -0.1 && airTicks > 5;
        boolean inAir = airborne && (Math.abs(dy) > 0.04 || air > 0.5f) && airTicks > 1;
        if (inAir && air < 0.05f) { jumpTime = 0; fallTime = 0; }
        jumpTime += dt / 20;
        if (falling) fallTime += dt / 20;
        landTime += dt / 20;

        // Inercia: se inclina hacia la curva, al arrancar y al frenar.
        float turn = net.minecraft.util.math.MathHelper.wrapDegrees(e.bodyYaw - e.prevBodyYaw);
        lean = ease(lean, Math.max(-6, Math.min(6, turn * 0.5f)) * speed, 0.2f);
        float accel = Math.min(1, limbSpeed * 1.6f) - speed;
        push = ease(push, Math.max(-5, Math.min(5, accel * 12)), 0.2f);
        speed = ease(speed, Math.min(1, limbSpeed * 1.6f), 0.25f);
        run = ease(run, e.isSprinting() ? 1 : 0, 0.2f);
        // Agacharse dura 0,35 s: arranca suave, acelera y frena al llegar.
        sneakT = Math.max(0, Math.min(1, sneakT + (e.isInSneakingPose() ? dt : -dt) / 7));
        sneak = sneakT * sneakT * (3 - 2 * sneakT);
        sit = ease(sit, e.hasVehicle() ? 1 : 0, 0.35f);
        sleep = ease(sleep, e.isSleeping() ? 1 : 0, 0.3f);
        swim = ease(swim, e.isInSwimmingPose() ? 1 : 0, 0.25f);
        elytra = ease(elytra, e.isFallFlying() ? 1 : 0, 0.25f);
        air = ease(air, inAir ? 1 : 0, 0.3f);
        fall = ease(fall, falling ? 1 : 0, 0.15f);
        limp = ease(limp, e.getHealth() <= e.getMaxHealth() * 0.3f ? 1 : 0, 0.1f);
        clock += dt / 20;
        double dx = e.getX() - e.prevX, dz = e.getZ() - e.prevZ, yaw = Math.toRadians(e.bodyYaw);
        float dir = -Math.sin(yaw) * dx + Math.cos(yaw) * dz < -0.02 ? -1 : 1; // hacia atras
        float length = Anim.get(run > 0.5f ? "Run" : "Walk").length;
        float rate = Math.max(0.55f, Math.min(1.25f, limbSpeed / 0.85f));
        phase = (phase + dir * dt / 20 * rate / length + 1) % 1;
        punchTime += dt / 20;
    }

    public float ease(float from, float to, float speedPerTick) {
        return from + (to - from) * (1 - (float) Math.pow(1 - speedPerTick, dt));
    }
}
