package dev.lumenmc.cosmetics.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.lumenmc.cosmetics.client.ClientConfig;
import dev.lumenmc.cosmetics.client.ClientState;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * A small "..." bubble above the head of players who are typing, drawn through the vanilla nametag submit path
 * (so shaders and culling treat it like a name). Only players whose client reports typing can show it.
 */
public final class TypingBubble {
    private static final Component BUBBLE = Component.literal("✎ ...");

    private TypingBubble() {
    }

    public static void collect(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        ClientConfig cfg = ClientConfig.get();
        if (!cfg.showBubble || mc.level == null || mc.player == null) return;
        var typing = ClientState.typing();
        if (typing.isEmpty()) return;
        PoseStack stack = context.poseStack();
        if (stack == null) return;
        var camera = context.levelState().cameraRenderState;
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        for (Player p : mc.level.players()) {
            if (!typing.contains(p.getUUID()) || p.isInvisible()) continue;
            if (p == mc.player && (!cfg.showOwnTyping || camera.isFirstPerson)) continue;
            Vec3 at = p.getPosition(partial).subtract(camera.pos);
            stack.pushPose();
            stack.translate(at.x, at.y, at.z);
            stack.scale((float) cfg.bubbleScale, (float) cfg.bubbleScale, (float) cfg.bubbleScale);
            // above the vanilla name tag (which sits at +0.5 over the head); -10 moves one text line up
            context.submitNodeCollector().submitNameTag(stack, new Vec3(0, p.getBbHeight() + 0.5, 0), -10, BUBBLE,
                    !p.isDiscrete(), 0xF000F0, camera);
            stack.popPose();
        }
    }
}
