package com.sarexstudio.anim;

import net.minecraft.client.model.ModelPart;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class Animator {
    private static final float D = (float) Math.PI / 180f;
    private static final int WAIST = 0, BODY = 1, HEAD = 2, RARM = 3, LARM = 4, RLEG = 5, LLEG = 6;

    /** parts en el orden: body, head, rightArm, leftArm, rightLeg, leftLeg. */
    public static void apply(LivingEntity e, float limbSpeed, float age, float swing, float yaw, float pitch,
                             ModelPart body, ModelPart head, ModelPart rArm, ModelPart lArm,
                             ModelPart rLeg, ModelPart lLeg) {
        State s = State.of(e);
        s.update(e, age, limbSpeed);

        float lookPitch = head.pitch, lookYaw = head.yaw;
        for (ModelPart p : new ModelPart[]{body, head, rArm, lArm, rLeg, lLeg}) p.resetTransform();
        head.pitch = lookPitch;
        head.yaw = lookYaw;

        float special = Math.min(1, s.sneak + s.sit + s.sleep + s.swim + s.elytra);
        float free = 1 - special;
        // En el aire las piernas siguen dando zancadas, como corriendo.
        float stride = Math.max(s.speed, 0.85f * s.air);
        float ground = 1 - Math.min(1, special + s.air);
        Anim.Vars v = new Anim.Vars(s.clock, stride, pitch, yaw);

        float[][] pose = new float[7][6];
        // El caminar de DEDsafio va dentro de "idle"; correr y cojear usan tus clips.
        dedsafio(pose, v, "idle", free * (1 - stride * Math.max(s.run, s.limp)));
        float moving = free * stride;
        cycle(pose, v, "Run", s.phase, moving * s.run * (1 - s.limp));
        cycle(pose, v, "Limp Walk", s.phase, moving * (1 - s.run) * s.limp);
        cycle(pose, v, "Limp Run", s.phase, moving * s.run * s.limp);
        sneaking(pose, v, s.sneak);
        dedsafio(pose, v, "sit", s.sit);
        dedsafio(pose, v, "sleep", s.sleep);
        dedsafio(pose, v, "swimming", s.swim);
        dedsafio(pose, v, "elytras", s.elytra);
        // Nadando y con elitros Minecraft ya gira el cuerpo; sentado ya baja al jugador.
        for (int i = 0; i < 6; i++) pose[WAIST][i] *= 1 - Math.min(1, s.swim + s.elytra);
        for (int i = 3; i < 6; i++) pose[WAIST][i] *= 1 - s.sit;
        // Respiracion estando quieto: un ciclo cada 4 segundos.
        float breath = (float) Math.pow(Math.sin(s.clock * Math.PI / 4), 2) * free * (1 - stride);
        pose[BODY][0] -= 0.9f * breath;
        pose[RARM][0] -= 1.2f * breath;
        pose[LARM][0] -= 1.2f * breath;
        pose[RARM][2] += 1.8f * breath;
        pose[LARM][2] -= 1.8f * breath;

        // Al agacharse o levantarse los brazos acompanan para equilibrar.
        float balance = (float) Math.sin(s.sneakT * Math.PI) * 9;
        pose[RARM][0] -= balance;
        pose[LARM][0] -= balance;

        // Tu golpe: cuerpo y cabeza siempre, piernas solo estando quieto.
        if (swing > 0 && s.lastSwing == 0 && s.punchTime > 0.5f) s.punchTime = 0;
        s.lastSwing = swing;
        Anim punch = Anim.get("Punch");
        if (s.punchTime < punch.length) {
            float w = Math.min(1, s.punchTime / 0.1f) * Math.min(1, (punch.length - s.punchTime) / 0.5f);
            float[][] p = new float[7][6];
            punch.add(p, v, s.punchTime, w);
            for (int b = 0; b < 7; b++)
                for (int i = 0; i < 6; i++) pose[b][i] += p[b][i] * (b >= RLEG ? 1 - s.speed : 1);
        }

        itemPose(e, s, 0, pose[RARM], v);
        itemPose(e, s, 1, pose[LARM], v);

        if (swing > 0) {
            boolean right = (e.preferredHand == Hand.MAIN_HAND) == (e.getMainArm() == Arm.RIGHT);
            Anim a = Anim.get(right ? "swing.main_hand" : "swing.off_hand");
            a.add(pose, v, swing * a.length, 1);
        }

        set(rLeg, pose[RLEG], false);
        set(lLeg, pose[LLEG], false);
        set(body, pose[BODY], true);
        set(rArm, pose[RARM], false);
        set(lArm, pose[LARM], false);
        attach(body, rArm);
        attach(body, lArm);
        // Cabeza: la mirada del jugador mas el movimiento de la animacion.
        float hp = head.pitch, hy = head.yaw;
        set(head, pose[HEAD], false);
        attach(body, head);
        head.pitch += hp;
        head.yaw += hy;

        for (ModelPart p : new ModelPart[]{body, head, rArm, lArm}) follow(p, pose[WAIST], p != head);
    }

    /** Animacion original de DEDsafio. La cabeza conserva la mirada del jugador. */
    private static void dedsafio(float[][] pose, Anim.Vars v, String name, float w) {
        float[][] p = new float[7][6];
        Anim.get(name).add(p, v, v.time(), w);
        p[HEAD][0] = p[HEAD][1] = 0;
        for (int b = 0; b < 7; b++)
            for (int i = 0; i < 6; i++) pose[b][i] += p[b][i];
    }

    /** En DEDsafio la cabeza y los brazos cuelgan del torso: se les suma su inclinacion. */
    private static void sneaking(float[][] pose, Anim.Vars v, float w) {
        if (w < 0.001f) return;
        float[][] p = new float[7][6];
        Anim.get("sneaking").add(p, v, v.time(), w);
        p[HEAD][0] = p[HEAD][1] = 0;
        float[] t = p[BODY];
        Quaternionf q = new Quaternionf().rotationZYX(t[2] * D, t[1] * D, t[0] * D);
        float[][] joints = {{HEAD, 0, -12}, {RARM, -5, -10}, {LARM, 5, -10}};
        for (float[] j : joints) {
            int b = (int) j[0];
            Vector3f r = q.transform(new Vector3f(j[1], j[2], 0));
            p[b][3] += r.x - j[1] + t[3];
            p[b][4] += t[4] - (r.y - j[2]);
            p[b][5] += r.z + t[5];
            if (b != HEAD) p[b][0] += t[0];
        }
        for (int b = 0; b < 7; b++)
            for (int i = 0; i < 6; i++) pose[b][i] += p[b][i];
    }

    private static void cycle(float[][] pose, Anim.Vars v, String name, float phase, float w) {
        Anim a = Anim.get(name);
        a.add(pose, v, ((phase + a.offset) % 1) * a.length, w);
    }

    private static void set(ModelPart m, float[] p, boolean torso) {
        float bx = m.pivotX, by = m.pivotY, bz = m.pivotZ;
        m.pitch = p[0] * D;
        m.yaw = p[1] * D;
        m.roll = p[2] * D;
        // El torso gira desde la cadera, no desde el cuello.
        if (torso) {
            Vector3f v = new Quaternionf().rotationZYX(m.roll, m.yaw, m.pitch).transform(new Vector3f(0, -12, 0));
            bx += v.x;
            by += 12 + v.y;
            bz += v.z;
        }
        m.pivotX = bx + p[3];
        m.pivotY = by - p[4];
        m.pivotZ = bz + p[5];
    }

    /** Pega cabeza y hombros al torso: nunca se separan del cuello. */
    private static void attach(ModelPart body, ModelPart part) {
        var t = part.getDefaultTransform();
        Vector3f v = new Quaternionf().rotationZYX(body.roll, body.yaw, body.pitch)
                .transform(new Vector3f(t.pivotX, t.pivotY, t.pivotZ));
        part.pivotX = body.pivotX + v.x;
        part.pivotY = body.pivotY + v.y;
        part.pivotZ = body.pivotZ + v.z;
    }

    private static void follow(ModelPart m, float[] parent, boolean rotate) {
        Quaternionf q = new Quaternionf().rotationZYX(parent[2] * D, parent[1] * D, parent[0] * D);
        Vector3f v = q.transform(new Vector3f(m.pivotX, m.pivotY - 12, m.pivotZ));
        m.pivotX = v.x + parent[3];
        m.pivotY = 12 + v.y - parent[4];
        m.pivotZ = v.z + parent[5];
        if (!rotate) return;
        Vector3f r = q.mul(new Quaternionf().rotationZYX(m.roll, m.yaw, m.pitch)).getEulerAnglesZYX(new Vector3f());
        m.pitch = r.x;
        m.yaw = r.y;
        m.roll = r.z;
    }

    /** Poses segun el objeto; side 0 = derecha, 1 = izquierda. */
    private static void itemPose(LivingEntity e, State s, int side, float[] out, Anim.Vars v) {
        boolean mainIsRight = e.getMainArm() == Arm.RIGHT;
        Hand hand = (side == 0) == mainIsRight ? Hand.MAIN_HAND : Hand.OFF_HAND;
        String suffix = side == 0 ? "_rightArm" : "_leftArm";
        ItemStack stack = e.getStackInHand(hand);
        String name = null;

        if (e.isUsingItem()) {
            Hand used = e.getActiveHand();
            String usedSuffix = (used == Hand.MAIN_HAND) == mainIsRight ? "_rightArm" : "_leftArm";
            String action = switch (e.getActiveItem().getUseAction()) {
                case BOW -> "bow";
                case CROSSBOW -> "crossbow_charge";
                case SPEAR -> "trident";
                case BLOCK -> "shield";
                case SPYGLASS -> "spyglass";
                case TOOT_HORN -> "goat_horn";
                case BRUSH -> "brush";
                case EAT, DRINK -> "eat";
                default -> null;
            };
            // Arco, ballesta y tridente mueven los dos brazos.
            boolean both = action != null && (action.equals("bow") || action.startsWith("crossbow") || action.equals("trident"));
            if (action != null && (both || used == hand)) name = action + usedSuffix;
        }
        if (name == null && stack.isOf(Items.CROSSBOW) && CrossbowItem.isCharged(stack)) name = "crossbow" + suffix;
        if (name == null && !stack.isEmpty() && s.swim + s.elytra < 0.5f) name = "item" + suffix;

        float[] arm = s.arm[side];
        if (name != null) {
            float[][] tmp = new float[7][6];
            Anim.get(name).add(tmp, v, s.clock, 1);
            float[] target = tmp[side == 0 ? RARM : LARM];
            for (int i = 0; i < 3; i++) arm[i] = s.armWeight[side] < 0.01f ? target[i] : s.ease(arm[i], target[i], 0.5f);
        }
        s.armWeight[side] = s.ease(s.armWeight[side], name != null ? 1 : 0, 0.4f);
        float w = s.armWeight[side];
        // Sostener un objeto suma al balanceo; las acciones lo reemplazan.
        boolean additive = name != null && name.startsWith("item");
        for (int i = 0; i < 3; i++) out[i] = additive ? out[i] + arm[i] * w : out[i] * (1 - w) + arm[i] * w;
    }
}
