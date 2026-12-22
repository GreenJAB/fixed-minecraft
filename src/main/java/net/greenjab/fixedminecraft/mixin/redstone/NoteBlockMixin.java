package net.greenjab.fixedminecraft.mixin.redstone;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.greenjab.fixedminecraft.registry.block.NewAmethystBlock;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.vibrations.VibrationSystem;
import org.jspecify.annotations.NonNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(NoteBlock.class)
public abstract class NoteBlockMixin extends Block {
    @Shadow
    public static float getPitchFromNote(int twoOctaveRangeNote) {
        throw new UnsupportedOperationException("Implemented via mixin");
    }

    public NoteBlockMixin(Properties properties) {
        super(properties);
    }

    @WrapOperation(method = "useWithoutItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;cycle(Lnet/minecraft/world/level/block/state/properties/Property;)Ljava/lang/Object;"))
    private Object goDownNote(BlockState instance, Property<Integer> property, Operation<Object> original,
                              @Local(argsOnly = true) BlockHitResult hitResult,
                              @Local(argsOnly = true) Player player,
                              @Local(argsOnly = true) BlockState state,
                              @Local(argsOnly = true)  Level level,
                              @Local(argsOnly = true)  BlockPos pos) {
        level.updateNeighbourForOutputSignal(pos, state.getBlock());
        if (player.hasInfiniteMaterials() && player.isShiftKeyDown()) return instance;
        if (isTopHalf(hitResult)) return original.call(instance, property);
        else return instance.setValue(property, getPrev(property.getPossibleValues(), instance.getValue(property)));
    }
    @Unique public final boolean isTopHalf(BlockHitResult hit) {
        Direction direction = hit.getDirection();
        if (direction == Direction.UP) return true;
        if (direction == Direction.DOWN) return false;
        BlockPos blockPos = hit.getBlockPos().relative(direction);
        Vec3 vec3d = hit.getLocation().subtract(blockPos.getX(), blockPos.getY(), blockPos.getZ());
        return vec3d.y() >= 0.5F;
    }

    @Unique private static <T> T getPrev(List<T> values, T value) {
        int i = values.indexOf(value) - 1;
        return (T)(i == -1 ? values.size()-1 : values.get(i));
    }

    @Override
    public boolean hasAnalogOutputSignal(@NonNull BlockState state)  {
        return true;
    }

    @Override
    public int getAnalogOutputSignal(@NonNull BlockState state, Level world, @NonNull BlockPos pos, @NonNull Direction direction) {
        return state.getValue(NoteBlock.NOTE);
    }

    @Inject(method = "playNote", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;blockEvent(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;II)V"
    ), cancellable = true)
    private void noteBlockAmethystResonate(Entity source, BlockState state, Level level, BlockPos pos, CallbackInfo ci) {
        if (level.getBlockState(pos.below()).is(Blocks.AMETHYST_BLOCK)) {
            int frequency = Math.clamp(state.getValue(NoteBlock.NOTE), 1, 15);
            level.gameEvent(VibrationSystem.getResonanceEventByFrequency(frequency), pos, GameEvent.Context.of(null, state));
            level.playSeededSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, NewAmethystBlock.AMETHYST_BLOCK_NOTE, SoundSource.RECORDS, 3.0F, getPitchFromNote(state.getValue(NoteBlock.NOTE)), level.getRandom().nextLong());
            if (!level.getBlockState(pos.above()).isFaceSturdy(level, pos.above(), Direction.DOWN))
                ((ServerLevel) level).sendParticles(ParticleTypes.NOTE,
                        pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 0, 1, 0.0, 0.0, state.getValue(NoteBlock.NOTE) / 24.0);
            ci.cancel();
        }
    }
}
