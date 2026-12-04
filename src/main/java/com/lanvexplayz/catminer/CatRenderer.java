
package com.lanvexplayz.catminer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(
        modid = CatMiner.MODID,
        value = Dist.CLIENT,
        bus = EventBusSubscriber.Bus.GAME
)
public class CatRenderer {

    private static final ResourceLocation FRONT =
            ResourceLocation.fromNamespaceAndPath(
                    "catminer", "textures/entity/cat_miner.png"
            );

    private static final ResourceLocation BACK =
            ResourceLocation.fromNamespaceAndPath(
                    "catminer", "textures/entity/cat_miner_back.png"
            );

    private static final int FRAMES = 127;
    private static final int COLUMNS = 6;

    private static final float SHEET_W = 1920.0F;
    private static final float SHEET_H = 3740.0F;

    private static final float FRAME_W = 320.0F;
    private static final float FRAME_H = 170.0F;

    private static final float WIDTH = 4.205273F;
    private static final float HEIGHT = 2.2341797F;

    private static final int HOLD_TICKS = 8;

    private static final Map<UUID, State> STATES =
            new HashMap<>();

    private static long ticks;

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {

        Minecraft mc = Minecraft.getInstance();

        if (mc.level == null) {
            STATES.clear();
            return;
        }

        if (mc.isPaused()) {
            return;
        }

        ++ticks;

        for (Player player : mc.level.players()) {

            if (player.swinging
                    && player.getMainHandItem().isEmpty()
                    && !player.isSpectator()) {

                State s = STATES.get(player.getUUID());

                if (s == null
                        || ticks - s.lastPunch > HOLD_TICKS) {

                    s = new State();
                    s.start = ticks;

                    STATES.put(player.getUUID(), s);
                }

                s.lastPunch = ticks;

            } else if (!player.getMainHandItem().isEmpty()) {

                STATES.remove(player.getUUID());
            }
        }
    }

    @SubscribeEvent
    public static void onRender(RenderPlayerEvent.Pre event) {

        Player player = event.getEntity();

        State s = STATES.get(player.getUUID());

        if (s == null || ticks - s.lastPunch > HOLD_TICKS) {
            return;
        }

        if (player.isSpectator() || player.isInvisible()) {
            return;
        }

        event.setCanceled(true);

        float partial = event.getPartialTick();

        float seconds = Math.max(
                0.0F,
                (float) (ticks - s.start) + partial
        ) / 20.0F;

        int frame = (int) (seconds * 30.0F) % FRAMES;

        float u0 = (frame % COLUMNS) * FRAME_W / SHEET_W;
        float u1 = u0 + FRAME_W / SHEET_W;

        float v0 = (frame / COLUMNS) * FRAME_H / SHEET_H;
        float v1 = v0 + FRAME_H / SHEET_H;

        PoseStack pose = event.getPoseStack();

        pose.pushPose();

        pose.mulPose(
                Axis.YP.rotationDegrees(
                        -Mth.rotLerp(
                                partial,
                                player.yBodyRotO,
                                player.yBodyRot
                        )
                )
        );

        int light = event.getPackedLight();

        float x = WIDTH / 2.0F;

        VertexConsumer front =
                event.getMultiBufferSource().getBuffer(
                        RenderType.entityCutoutNoCull(FRONT)
                );

        quad(
                front, pose,
                -x, x, 0.006F,
                u0, u1, v0, v1,
                light, 1.0F
        );

        VertexConsumer back =
                event.getMultiBufferSource().getBuffer(
                        RenderType.entityCutoutNoCull(BACK)
                );

        quad(
                back, pose,
                x, -x, -0.006F,
                u0, u1, v0, v1,
                light, -1.0F
        );

        pose.popPose();
    }

    private static void quad(
            VertexConsumer c,
            PoseStack pose,
            float left,
            float right,
            float z,
            float u0,
            float u1,
            float v0,
            float v1,
            int light,
            float nz
    ) {

        PoseStack.Pose p = pose.last();

        vertex(c, p, left, 0.0F, z, u0, v1, light, nz);
        vertex(c, p, right, 0.0F, z, u1, v1, light, nz);
        vertex(c, p, right, HEIGHT, z, u1, v0, light, nz);
        vertex(c, p, left, HEIGHT, z, u0, v0, light, nz);
    }

    private static void vertex(
            VertexConsumer c,
            PoseStack.Pose pose,
            float x,
            float y,
            float z,
            float u,
            float v,
            int light,
            float nz
    ) {

        c.addVertex(pose.pose(), x, y, z)
                .setColor(255, 255, 255, 255)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, 0.0F, 0.0F, nz);
    }

    private static final class State {

        long start;
        long lastPunch;
    }
}
