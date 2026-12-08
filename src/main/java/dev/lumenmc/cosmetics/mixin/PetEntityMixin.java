package dev.lumenmc.cosmetics.mixin;

import dev.lumenmc.cosmetics.pets.PetService;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Pets are scenery: no boarding boats or minecarts, no catching arrows, no holding pressure plates or tripwires. */
@Mixin(Entity.class)
public abstract class PetEntityMixin {
    private boolean lumencosmetics$isPet() {
        return ((Entity) (Object) this).entityTags().contains(PetService.TAG);
    }

    @Inject(method = "canRide", at = @At("HEAD"), cancellable = true)
    private void lumencosmetics$noRiding(Entity vehicle, CallbackInfoReturnable<Boolean> cir) {
        if (lumencosmetics$isPet()) cir.setReturnValue(false);
    }

    @Inject(method = "canBeHitByProjectile", at = @At("HEAD"), cancellable = true)
    private void lumencosmetics$noProjectiles(CallbackInfoReturnable<Boolean> cir) {
        if (lumencosmetics$isPet()) cir.setReturnValue(false);
    }

    @Inject(method = "isIgnoringBlockTriggers", at = @At("HEAD"), cancellable = true)
    private void lumencosmetics$noTriggers(CallbackInfoReturnable<Boolean> cir) {
        if (lumencosmetics$isPet()) cir.setReturnValue(true);
    }
}
