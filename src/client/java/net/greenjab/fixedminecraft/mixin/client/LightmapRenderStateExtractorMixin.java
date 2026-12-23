package net.greenjab.fixedminecraft.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Lightmap;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Lightmap.class)
public abstract class LightmapRenderStateExtractorMixin {

    @ModifyExpressionValue(method = "render", at =
    @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/state/LightmapRenderState;skyLightColor:Lorg/joml/Vector3fc;", opcode = Opcodes.GETFIELD))
    private Vector3fc moonShading(Vector3fc original) {
        int moon = Minecraft.getInstance().level.environmentAttributes().getValue(EnvironmentAttributes.MOON_PHASE, Minecraft.getInstance().player.blockPosition()).index();
        float light = 0.2f*Math.abs(moon-4)+0.4f;
        return original.mul(light, new Vector3f(original.x(), original.y(), original.z()));
    }
}
