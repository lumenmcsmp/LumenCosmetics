package dev.lumenmc.cosmetics.mixin;

import dev.lumenmc.cosmetics.namecolor.NameColors;
import net.minecraft.world.scores.TeamColor;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The name in chat, death messages, /tell and so on carries the player's name colour (what the server writes; nametags use team packets). */
@Mixin(Player.class)
public abstract class PlayerDisplayNameMixin {
    @Inject(method = "getDisplayName", at = @At("RETURN"), cancellable = true)
    private void lumencosmetics$nameColor(CallbackInfoReturnable<Component> cir) {
        if (!((Object) this instanceof ServerPlayer self)) return;
        TeamColor color = NameColors.get(self.getUUID());
        if (color != null) cir.setReturnValue(cir.getReturnValue().copy().withStyle(NameColors.style(color)));
    }
}
