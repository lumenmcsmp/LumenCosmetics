package dev.lumenmc.cosmetics.mixin;

import dev.lumenmc.cosmetics.typing.TypingService;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Appends the typing marker to the tab list entry (null display name = vanilla default, so build it). */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
    @Inject(method = "getTabListDisplayName", at = @At("RETURN"), cancellable = true)
    private void lumencosmetics$typing(CallbackInfoReturnable<Component> cir) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        if (!TypingService.isTyping(self.getUUID())) return;
        Component base = cir.getReturnValue() != null ? cir.getReturnValue() : self.getName();
        cir.setReturnValue(base.copy().append(TypingService.MARK));
    }
}
