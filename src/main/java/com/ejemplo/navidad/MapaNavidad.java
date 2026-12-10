package com.ejemplo.navidad;

import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.world.chunk.ChunkStatus;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

public class MapaNavidad {
    private static final int HALF = 150;
    private static final int GROUND = 63;
    private static final int CX = 60, CZ = 0, R0 = 55, PR = 16, H = 70;
    private static final int TOP = GROUND + H;
    private static final int POR_TICK = 300; // comandos por tick, para no lagear

    private static final Deque<Runnable> cola = new ArrayDeque<>();
    private static final Random rnd = new Random(12);
    private static MinecraftServer servidor;
    private static ServerCommandSource fuente;

    public static void registrar() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(CommandManager.literal("mapa")
                        .requires(src -> src.hasPermissionLevel(2))
                        .then(CommandManager.literal("navidad")
                                .executes(MapaNavidad::ejecutar))));

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (int i = 0; i < POR_TICK && !cola.isEmpty(); i++) {
                cola.poll().run();
            }
        });
    }

    private static int ejecutar(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        if (!cola.isEmpty()) {
            src.sendError(Text.literal("Ya hay un mapa construyéndose, esperá."));
            return 0;
        }

        servidor = src.getServer();
        fuente = src;

        // Carga los chunks del área (puede tardar unos segundos la primera vez)
        ServerWorld mundo = src.getWorld();
        int c = HALF / 16 + 1;
        for (int cx = -c; cx <= c; cx++) {
            for (int cz = -c; cz <= c; cz++) {
                mundo.getChunk(cx, cz, ChunkStatus.FULL, true);
            }
        }

        construir();

        src.sendFeedback(() -> Text.literal(
                "Mapa navideño en construcción (" + cola.size() + " tareas). Esperá un par de minutos."), true);
        return 1;
    }

    // ---------- Helpers ----------

    private static void cmd(String c) {
        cola.add(() -> servidor.getCommandManager().executeWithPrefix(fuente, c));
    }

    private static void fill(int x1, int y1, int z1, int x2, int y2, int z2, String bloque) {
        int ax = Math.min(x1, x2), bx = Math.max(x1, x2);
        int ay = Math.min(y1, y2), by = Math.max(y1, y2);
        int az = Math.min(z1, z2), bz = Math.max(z1, z2);
        for (int x = ax; x <= bx; x += 32)
            for (int y = ay; y <= by; y += 32)
                for (int z = az; z <= bz; z += 32)
                    cmd("fill " + x + " " + y + " " + z + " "
                            + Math.min(x + 31, bx) + " " + Math.min(y + 31, by) + " " + Math.min(z + 31, bz)
                            + " minecraft:" + bloque);
    }

    private static void set(int x, int y, int z, String bloque) {
        cmd("setblock " + x + " " + y + " " + z + " minecraft:" + bloque);
    }

    // ---------- Construcción ----------

    private static void construir() {
        // 1. Limpiar la zona
        fill(-HALF, GROUND + 1, -HALF, HALF, TOP + 5, HALF, "air");

        // 2. Suelo: piedra abajo, nieve arriba, parches de hielo para variar
        fill(-HALF, 56, -HALF, HALF, GROUND - 1, HALF, "stone");
        fill(-HALF, GROUND, -HALF, HALF, GROUND, HALF, "snow_block");
        for (int x = -HALF; x < HALF; x += 12)
            for (int z = -HALF; z < 100; z += 12)
                if (rnd.nextInt(4) == 0)
                    fill(x, GROUND, z, x + 5, GROUND, z + 5, "packed_ice");

        // 3. Mar congelado al sur
        fill(-HALF, GROUND, 110, HALF, GROUND, HALF, "blue_ice");

        // 4. Pueblo, plaza y árbol central
        for (int i = 0; i < 3; i++)
            for (int j = 0; j < 2; j++)
                casa(-130 + i * 16, -40 + j * 20);

        fill(-122, GROUND, -4, -108, GROUND, 6, "packed_ice");
        for (int[] p : new int[][]{{-122, -4}, {-108, -4}, {-122, 6}, {-108, 6}}) {
            set(p[0], GROUND + 1, p[1], "spruce_fence");
            set(p[0], GROUND + 2, p[1], "sea_lantern");
        }
        arbol(-115, 1);

        // 5. Camino de hielo, bosque, montaña, espiral y pilares
        camino();
        bosque();
        montana();
        espiral();
        pilares();
    }

    private static void casa(int x, int z) {
        int w = 9, d = 7, y0 = GROUND + 1;
        int xf = x + w - 1, zf = z + d - 1, mx = x + w / 2;

        // Paredes de jengibre con franja de glaseado
        fill(x, y0, z, xf, y0 + 3, zf, "brown_terracotta");
        fill(x, y0 + 2, z, xf, y0 + 2, zf, "white_concrete");
        fill(x + 1, y0, z + 1, xf - 1, y0 + 2, zf - 1, "air");
        fill(x + 1, y0, z + 1, xf - 1, y0, zf - 1, "spruce_planks");

        // Esquinas de madera tallada
        for (int cx : new int[]{x, xf})
            for (int cz : new int[]{z, zf})
                fill(cx, y0, cz, cx, y0 + 3, cz, "stripped_spruce_log");

        // Techo blanco con borde rojo, nieve encima y chimenea
        fill(x - 1, y0 + 4, z - 1, xf + 1, y0 + 4, zf + 1, "red_concrete");
        fill(x, y0 + 4, z, xf, y0 + 4, zf, "white_concrete");
        fill(x, y0 + 5, z, xf, y0 + 5, zf, "white_concrete");
        fill(x + 1, y0 + 6, z + 1, xf - 1, y0 + 6, zf - 1, "white_concrete");
        fill(x + 1, y0 + 7, z + 1, xf - 1, y0 + 7, zf - 1, "snow");
        fill(xf - 2, y0 + 4, z + 2, xf - 2, y0 + 6, z + 2, "bricks");

        // Puerta y ventanas
        set(mx, y0, z, "spruce_door[facing=south,half=lower]");
        set(mx, y0 + 1, z, "spruce_door[facing=south,half=upper]");
        for (int wx : new int[]{x + 2, xf - 2}) {
            set(wx, y0 + 1, z, "white_stained_glass");
            set(wx, y0 + 1, zf, "white_stained_glass");
        }
    }

    private static int pz(int x) {
        return (int) Math.round(6 * Math.sin(x / 15.0));
    }

    private static void camino() {
        for (int x = -108; x <= 5; x++) {
            int zc = pz(x);
            fill(x, GROUND, zc - 1, x, GROUND, zc + 1, "packed_ice");
        }
    }

    private static void bosque() {
        Set<String> usados = new HashSet<>();
        int puestos = 0;
        for (int i = 0; i < 800 && puestos < 160; i++) {
            int x = -84 + rnd.nextInt(85);   // -84 a 0
            int z = -45 + rnd.nextInt(91);   // -45 a 45
            if (Math.abs(z - pz(x)) <= 4) continue;          // no tapar el camino
            if (!usados.add((x / 3) + "," + (z / 3))) continue; // no pegar árboles
            arbol(x, z);
            puestos++;
        }
    }

    private static void arbol(int x, int z) {
        int h = 6 + rnd.nextInt(3);
        int top = GROUND + h;

        // Hojas: capas que se achican hacia arriba
        for (int y = GROUND + 3; y <= top + 1; y++) {
            int r = Math.max(0, 3 - (y - (GROUND + 3)) / 2);
            if (r == 0) set(x, y, z, "spruce_leaves");
            else fill(x - r, y, z - r, x + r, y, z + r, "spruce_leaves");
        }

        // Tronco encima de las hojas y nieve en la punta
        fill(x, GROUND + 1, z, x, top, z, "spruce_log");
        set(x, top + 2, z, "snow");

        // Adornos de colores
        String[] adornos = {"red_wool", "yellow_wool", "light_blue_wool"};
        for (int i = 0; i < 2; i++) {
            int ox = rnd.nextInt(5) - 2, oz = rnd.nextInt(5) - 2;
            if (ox != 0 || oz != 0)
                set(x + ox, GROUND + 4, z + oz, adornos[rnd.nextInt(adornos.length)]);
        }
    }

    private static int altura(double d) {
        if (d >= R0) return GROUND;
        if (d <= PR) return TOP;
        double t = (d - PR) / (double) (R0 - PR);
        return GROUND + (int) Math.round(H * Math.pow(1 - t, 1.3));
    }

    private static void montana() {
        for (int x = CX - R0; x <= CX + R0; x++) {
            for (int z = CZ - R0; z <= CZ + R0; z++) {
                double d = Math.hypot(x - CX, z - CZ);
                if (d >= R0) continue;
                int h = altura(d);
                if (h <= GROUND) continue;
                if (h - 1 > GROUND) fill(x, GROUND + 1, z, x, h - 1, z, "stone");
                fill(x, h, z, x, h, z, d <= PR ? "blue_ice" : "snow_block");
            }
        }
    }

    private static void espiral() {
        int pasos = 1300, vueltas = 4;
        double rini = R0 - 3, rfin = PR - 2;
        for (int i = 0; i <= pasos; i++) {
            double t = i / (double) pasos;
            double ang = Math.PI + 2 * Math.PI * vueltas * t;
            double rp = rini + (rfin - rini) * t;
            for (int off = -1; off <= 1; off++) {
                double r = rp + off;
                int x = (int) Math.round(CX + r * Math.cos(ang));
                int z = (int) Math.round(CZ + r * Math.sin(ang));
                set(x, altura(Math.hypot(x - CX, z - CZ)), z, "packed_ice");
            }
        }
    }

    private static void pilares() {
        // Pilar central
        fill(CX - 2, TOP + 1, CZ - 2, CX + 2, TOP + 14, CZ + 2, "packed_ice");
        fill(CX - 2, TOP + 15, CZ - 2, CX + 2, TOP + 15, CZ + 2, "blue_ice");

        // 8 pilares alrededor del círculo de hielo
        for (int k = 0; k < 8; k++) {
            double a = k * Math.PI / 4;
            int x = (int) Math.round(CX + 11 * Math.cos(a));
            int z = (int) Math.round(CZ + 11 * Math.sin(a));
            fill(x, TOP + 1, z, x, TOP + 9, z, "packed_ice");
            set(x, TOP + 10, z, "blue_ice");
        }
    }
}
