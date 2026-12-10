package dev.lumenmc.cosmetics.mixin;

import dev.lumenmc.cosmetics.namecolor.NameColors;
import dev.lumenmc.cosmetics.typing.TypingService;
import net.minecraft.world.scores.TeamColor;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.PlayerTeam;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The tab list entry: the name colour of {@link NameColors} and the typing marker (null display name = vanilla default, so build it).
 * Another mod's own custom tab name is kept as it is, only the marker is added to it.
 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
    @Inject(method = "getTabListDisplayName", at = @At("RETURN"), cancellable = true)
    private void lumencosmetics$tabName(CallbackInfoReturnable<Component> cir) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        TeamColor color = NameColors.get(self.getUUID());
        boolean typing = TypingService.isTyping(self.getUUID());
        if (color == null && !typing) return;
        Component base = cir.getReturnValue();
        if (base == null) {
            base = PlayerTeam.formatNameForTeam(self.getTeam(), self.getName());
            if (color != null) base = base.copy().withStyle(NameColors.style(color));
        }
        cir.setReturnValue(typing ? base.copy().append(TypingService.MARK) : base);
    }
}
