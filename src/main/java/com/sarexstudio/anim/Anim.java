package com.sarexstudio.anim;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Lee animaciones formato Bedrock (con expresiones Molang). */
public final class Anim {
    public static final String[] BONES = {"waist", "body", "head", "right_arm", "left_arm", "right_leg", "left_leg"};

    public record Vars(float time, float speed, float pitch, float yaw) {}
    private interface Expr { float get(Vars v); }
    private record Key(float t, Expr[] v) {}

    private final Map<String, List<Key>> tracks = new HashMap<>();
    public float length, offset;
    private boolean loop;

    /** pose[hueso] = rotacion xyz (grados) y posicion xyz; suma este clip con peso w. */
    public void add(float[][] pose, Vars vars, float time, float w) {
        if (w < 0.001f) return;
        float t = length <= 0 ? 0 : loop ? time % length : Math.min(time, length);
        for (int b = 0; b < BONES.length; b++) {
            for (int c = 0; c < 2; c++) {
                List<Key> k = tracks.get(BONES[b] + c);
                if (k == null) continue;
                for (int a = 0; a < 3; a++) pose[b][c * 3 + a] += sample(k, t, a, vars, loop) * w;
            }
        }
    }

    /** Catmull-rom entre fotogramas: mas suave que la interpolacion lineal. */
    private static float sample(List<Key> k, float t, int a, Vars v, boolean loop) {
        int n = k.size(), i = 0;
        if (n == 1 || t <= k.get(0).t) return k.get(0).v[a].get(v);
        if (t >= k.get(n - 1).t) return k.get(n - 1).v[a].get(v);
        while (k.get(i + 1).t < t) i++;
        float u = (t - k.get(i).t) / (k.get(i + 1).t - k.get(i).t);
        float p0 = k.get(i > 0 ? i - 1 : loop ? n - 2 : 0).v[a].get(v), p1 = k.get(i).v[a].get(v);
        float p2 = k.get(i + 1).v[a].get(v), p3 = k.get(i + 2 < n ? i + 2 : loop ? 1 : n - 1).v[a].get(v);
        return 0.5f * (2 * p1 + (p2 - p0) * u + (2 * p0 - 5 * p1 + 4 * p2 - p3) * u * u
                + (3 * p1 - p0 - 3 * p2 + p3) * u * u * u);
    }

    private static final Map<String, Anim> ALL = new HashMap<>();
    static {
        load("sarex.json");
        load("dedsafio.json");
    }

    public static Anim get(String name) {
        return Objects.requireNonNull(ALL.get(name), "Falta la animacion " + name);
    }

    private static void load(String file) {
        try (Reader r = new InputStreamReader(Objects.requireNonNull(
                Anim.class.getResourceAsStream("/assets/sarexanim/" + file)), StandardCharsets.UTF_8)) {
            var all = JsonParser.parseReader(r).getAsJsonObject().getAsJsonObject("animations");
            for (var e : all.entrySet()) {
                JsonObject o = e.getValue().getAsJsonObject();
                Anim anim = new Anim();
                anim.length = o.has("animation_length") ? o.get("animation_length").getAsFloat() : 0;
                anim.loop = o.has("loop") && o.get("loop").getAsBoolean();
                anim.offset = o.has("phase_offset") ? o.get("phase_offset").getAsFloat() : 0;
                for (var bone : o.getAsJsonObject("bones").entrySet()) {
                    anim.track(bone.getKey(), 0, bone.getValue().getAsJsonObject().get("rotation"));
                    anim.track(bone.getKey(), 1, bone.getValue().getAsJsonObject().get("position"));
                }
                ALL.put(e.getKey(), anim);
            }
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private void track(String bone, int channel, JsonElement el) {
        if (el == null) return;
        List<Key> keys = new ArrayList<>();
        if (el.isJsonArray()) {
            keys.add(new Key(0, vector(el.getAsJsonArray())));
        } else {
            for (var k : el.getAsJsonObject().entrySet())
                keys.add(new Key(Float.parseFloat(k.getKey()), vector(k.getValue().getAsJsonArray())));
            keys.sort(Comparator.comparingDouble(Key::t));
        }
        tracks.put(bone + channel, keys);
    }

    private static Expr[] vector(JsonArray a) {
        Expr[] out = new Expr[3];
        for (int i = 0; i < 3; i++) out[i] = new Parser(a.get(i).getAsString()).sum();
        return out;
    }

    /** Parser minimo de Molang: + - * / parentesis, math.sin/cos/clamp y query.*. */
    private static final class Parser {
        private final String s;
        private int i;

        Parser(String src) { s = src.replace(" ", ""); }

        private boolean eat(char c) {
            if (i < s.length() && s.charAt(i) == c) { i++; return true; }
            return false;
        }

        Expr sum() {
            Expr l = product();
            while (true) {
                Expr a = l;
                if (eat('+')) { Expr b = product(); l = v -> a.get(v) + b.get(v); }
                else if (eat('-')) { Expr b = product(); l = v -> a.get(v) - b.get(v); }
                else return l;
            }
        }

        private Expr product() {
            Expr l = unary();
            while (true) {
                Expr a = l;
                if (eat('*')) { Expr b = unary(); l = v -> a.get(v) * b.get(v); }
                else if (eat('/')) { Expr b = unary(); l = v -> a.get(v) / b.get(v); }
                else return l;
            }
        }

        private Expr unary() {
            if (eat('-')) { Expr e = unary(); return v -> -e.get(v); }
            if (eat('(')) { Expr e = sum(); eat(')'); return e; }
            int start = i;
            while (i < s.length() && (Character.isLetterOrDigit(s.charAt(i)) || s.charAt(i) == '.' || s.charAt(i) == '_')) i++;
            String w = s.substring(start, i);
            switch (w) {
                case "query.anim_time": return Vars::time;
                case "query.ground_speed": return Vars::speed;
                case "query.pitch": return Vars::pitch;
                case "query.yaw": return Vars::yaw;
                case "math.sin", "math.cos": {
                    eat('(');
                    Expr e = sum();
                    eat(')');
                    return w.endsWith("sin") ? v -> (float) Math.sin(Math.toRadians(e.get(v)))
                            : v -> (float) Math.cos(Math.toRadians(e.get(v)));
                }
                case "math.clamp": {
                    eat('(');
                    Expr x = sum(); eat(',');
                    Expr lo = sum(); eat(',');
                    Expr hi = sum(); eat(')');
                    return v -> Math.max(lo.get(v), Math.min(hi.get(v), x.get(v)));
                }
                default: {
                    float n = Float.parseFloat(w);
                    return v -> n;
                }
            }
        }
    }
}
