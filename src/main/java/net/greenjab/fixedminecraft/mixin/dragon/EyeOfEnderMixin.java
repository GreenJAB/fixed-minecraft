package net.greenjab.fixedminecraft.mixin.dragon;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.projectile.EyeOfEnder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EyeOfEnder.class)
public abstract class EyeOfEnderMixin {

    @WrapOperation(method = "signalTo", at = @At(
            value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextInt(I)I"
    ))
    private int dontBreakEyes(RandomSource instance, int i, Operation<Integer> original) {
        return 0;
    }
}
