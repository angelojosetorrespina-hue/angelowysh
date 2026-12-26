package com.tejedor;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

public class Balanceo implements ClientModInitializer {
    // Ajustes: cambia estos números a tu gusto
    static final double ALCANCE = 56;
    static final double IMPULSO_ARRIBA = 0.45;
    static final double IMPULSO_AL_SOLTAR = 0.40;
    static final double VELOCIDAD_MAX = 1.8;

    public static final Vec3d[] ancla = new Vec3d[2];
    static final Vec3d[] mira = new Vec3d[2];
    static final double[] largo = new double[2];
    static final boolean[] antes = new boolean[2];
    public static int giro;          // ticks que quedan de voltereta
    public static final int GIRO_TOTAL = 16;
    public static boolean enAire;    // conserva impulso tras soltar

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        WorldRenderEvents.AFTER_ENTITIES.register(this::dibujar);
        HudRenderCallback.EVENT.register((ctx, contador) -> indicador(ctx));
        // Con guante en la mano izquierda, el clic izquierdo lanza en vez de golpear
        ClientPreAttackCallback.EVENT.register((mc, p, clics) -> tiene(p, 1));
    }

    static boolean tiene(ClientPlayerEntity p, int lado) {
        return (lado == 0 ? p.getMainHandStack() : p.getOffHandStack()).isOf(TejedorMod.GUANTES);
    }

    public static boolean colgado() { return ancla[0] != null || ancla[1] != null; }

    static void limpiar() {
        for (int i = 0; i < 2; i++) { ancla[i] = null; mira[i] = null; antes[i] = false; }
        enAire = false;
        giro = 0;
    }

    void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null) { limpiar(); return; }
        if (mc.isPaused()) return;
        if (giro > 0) giro--;

        boolean puede = mc.currentScreen == null && !p.getAbilities().flying
                && !p.hasVehicle() && !p.isTouchingWater();
        boolean solto = false;
        for (int i = 0; i < 2; i++) {
            mira[i] = puede && tiene(p, i) ? buscar(mc, p, i) : null;
            boolean pulsado = puede && tiene(p, i)
                    && (i == 0 ? mc.options.useKey : mc.options.attackKey).isPressed();
            if (pulsado && !antes[i] && mira[i] != null) lanzar(p, i);
            if (!pulsado && ancla[i] != null) { ancla[i] = null; solto = true; }
            antes[i] = pulsado;
        }
        if (solto && !colgado()) impulsoFinal(p);

        if (colgado()) columpiar(mc, p);
        else if (enAire) {
            if (p.isOnGround() || p.isTouchingWater() || p.getAbilities().flying) enAire = false;
            else {
                Vec3d v = p.getVelocity();
                p.setVelocity(esquivar(mc, p, new Vec3d(v.x * 1.06, v.y, v.z * 1.06)));
            }
        }
    }

    // Punto de enganche de cada lado: primero hacia ese lado, luego más alto
    static Vec3d buscar(MinecraftClient mc, ClientPlayerEntity p, int lado) {
        float s = lado == 0 ? 1 : -1;
        float[] pitches = {p.getPitch(), -30, -45, -60, -75};
        float[] yaws = {14, 30, 50, 0, 70};
        Vec3d ojos = p.getEyePos();
        for (float pitch : pitches) {
            for (float yaw : yaws) {
                Vec3d dir = Vec3d.fromPolar(pitch, p.getYaw() + yaw * s);
                BlockHitResult hit = mc.world.raycast(new RaycastContext(ojos,
                        ojos.add(dir.multiply(ALCANCE)), RaycastContext.ShapeType.COLLIDER,
                        RaycastContext.FluidHandling.NONE, p));
                if (hit.getType() == HitResult.Type.BLOCK && hit.getPos().y > p.getY() + 4) return hit.getPos();
            }
        }
        return null;
    }

    void lanzar(ClientPlayerEntity p, int i) {
        ancla[i] = mira[i];
        largo[i] = ancla[i].distanceTo(p.getPos()) * 0.92;
        giro = 0;
        Vec3d f = Vec3d.fromPolar(0, p.getYaw()).multiply(0.3);
        Vec3d v = p.getVelocity();
        p.setVelocity(v.x + f.x, Math.max(v.y, IMPULSO_ARRIBA), v.z + f.z);
        p.swingHand(i == 0 ? net.minecraft.util.Hand.MAIN_HAND : net.minecraft.util.Hand.OFF_HAND);
        p.playSound(SoundEvents.ENTITY_FISHING_BOBBER_THROW, 1f, 1.4f);
    }

    void impulsoFinal(ClientPlayerEntity p) {
        if (p.isOnGround()) return;
        Vec3d v = p.getVelocity();
        p.setVelocity(v.x * 1.1, v.y + IMPULSO_AL_SOLTAR, v.z * 1.1);
        enAire = true;
        if (v.horizontalLength() > 0.5) giro = GIRO_TOTAL;
    }

    void columpiar(MinecraftClient mc, ClientPlayerEntity p) {
        Vec3d v = p.getVelocity();
        if (!p.isOnGround()) v = new Vec3d(v.x * 1.075, v.y, v.z * 1.075);
        v = v.add(Vec3d.fromPolar(0, p.getYaw()).multiply(0.035));
        if (v.y < 0) v = v.add(0, 0.022, 0);
        boolean solto = false;
        for (int i = 0; i < 2; i++) {
            if (ancla[i] == null) continue;
            Vec3d hacia = ancla[i].subtract(p.getPos());
            Vec3d dir = hacia.normalize();
            if (p.getPos().add(v).distanceTo(ancla[i]) > largo[i]) {
                double radial = v.dotProduct(dir);
                if (radial < 0) v = v.subtract(dir.multiply(radial));
                v = v.add(dir.multiply(Math.min(Math.max(hacia.length() - largo[i], 0) * 0.12, 0.35)));
            }
            if (largo[i] > 8) largo[i] -= 0.1;
            if (p.getY() > ancla[i].y - 1) { ancla[i] = null; solto = true; }
        }
        p.setVelocity(esquivar(mc, p, v));
        if (solto && !colgado()) impulsoFinal(p);
    }

    // Revisa el recorrido en pasos de medio bloque para no saltarse paredes finas
    static boolean libre(MinecraftClient mc, ClientPlayerEntity p, Vec3d v) {
        double alcance = Math.max(2.5, v.length() * 9);
        Vec3d dir = v.normalize();
        for (double d = 0.5; d <= alcance; d += 0.5) {
            if (!mc.world.isSpaceEmpty(p, p.getBoundingBox().offset(dir.multiply(d)))) return false;
        }
        return true;
    }

    // Prueba desvíos de menor a mayor y elige el primero despejado
    static Vec3d esquivar(MinecraftClient mc, ClientPlayerEntity p, Vec3d v) {
        if (v.length() > VELOCIDAD_MAX) v = v.normalize().multiply(VELOCIDAD_MAX);
        if (v.length() < 0.15 || (v.y < 0 && v.horizontalLength() < 0.15) || libre(mc, p, v)) return v;
        float[] angulos = {0, 0.3f, -0.3f, 0.6f, -0.6f, 1.0f, -1.0f, 1.5f, -1.5f};
        double[] subidas = {0, 0.3, 0.6, 1.0};
        for (float a : angulos) {
            for (double subir : subidas) {
                Vec3d r = v.rotateY(a).add(0, subir, 0);
                if (libre(mc, p, r)) return v.lerp(r, 0.7);
            }
        }
        return new Vec3d(v.x * 0.3, 0.35, v.z * 0.3);   // sin salida: frena y sube
    }

    // Indicador junto a la mira: verde = hay donde engancharse, rojo = no
    static void indicador(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.options.hudHidden) return;
        int cx = ctx.getScaledWindowWidth() / 2, cy = ctx.getScaledWindowHeight() / 2;
        for (int i = 0; i < 2; i++) {
            if (!tiene(p, i)) continue;
            int x = cx + (i == 0 ? 10 : -14);
            int color = ancla[i] != null ? 0xFFFFFFFF : mira[i] != null ? 0xFF33FF77 : 0xFFFF4444;
            ctx.fill(x, cy - 2, x + 4, cy + 2, color);
            if (mira[i] != null) {
                String texto = (int) p.getPos().distanceTo(mira[i]) + "m";
                ctx.drawTextWithShadow(mc.textRenderer, texto, i == 0 ? x : x - 12, cy + 6, color);
            }
        }
    }

    void dibujar(WorldRenderContext ctx) {
        ClientPlayerEntity p = MinecraftClient.getInstance().player;
        if (p == null || ctx.consumers() == null) return;
        float delta = ctx.tickCounter().getTickDelta(false);
        Vec3d cam = ctx.camera().getPos();
        MatrixStack.Entry e = ctx.matrixStack().peek();
        VertexConsumer vc = ctx.consumers().getBuffer(RenderLayer.getLines());
        for (int i = 0; i < 2; i++) {
            if (ancla[i] != null) {
                Vec3d lado = Vec3d.fromPolar(0, p.getYaw(delta) + 90).multiply(i == 0 ? 0.35 : -0.35);
                Vec3d mano = p.getLerpedPos(delta).add(0, 1.2, 0).add(lado);
                for (double g = -0.02; g <= 0.021; g += 0.02) {
                    linea(vc, e, mano.add(0, g, 0).subtract(cam), ancla[i].add(0, g, 0).subtract(cam), 255);
                }
            } else if (mira[i] != null) {          // cruz en el punto de disparo
                Vec3d c = mira[i].subtract(cam);
                linea(vc, e, c.add(-0.3, 0, 0), c.add(0.3, 0, 0), 120);
                linea(vc, e, c.add(0, -0.3, 0), c.add(0, 0.3, 0), 120);
                linea(vc, e, c.add(0, 0, -0.3), c.add(0, 0, 0.3), 120);
            }
        }
    }

    static void linea(VertexConsumer vc, MatrixStack.Entry e, Vec3d a, Vec3d b, int rojo) {
        Vec3d n = b.subtract(a).normalize();
        for (Vec3d q : new Vec3d[]{a, b}) {
            vc.vertex(e, (float) q.x, (float) q.y, (float) q.z).color(rojo, 245, 255, 255)
              .normal(e, (float) n.x, (float) n.y, (float) n.z);
        }
    }
}
