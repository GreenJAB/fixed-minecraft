package net.greenjab.fixedminecraft.mixin.mobs;

import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.BreakDoorGoal;
import net.minecraft.world.entity.ai.goal.DoorInteractGoal;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin( BreakDoorGoal.class)
public abstract class BreakDoorGoalMixin extends DoorInteractGoal {

    public BreakDoorGoalMixin(Mob mob) {
        super(mob);
    }

    @Inject(method = "canUse", at = @At(value = "INVOKE",
                                        target = "Lnet/minecraft/world/entity/ai/goal/BreakDoorGoal;getServerLevel(Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/server/level/ServerLevel;"
    ), cancellable = true)
    public void breakDoor(CallbackInfoReturnable<Boolean> cir) {
        BlockState door = this.mob.level().getBlockState(this.doorPos);
        if ((door.getBlock() instanceof DoorBlock)) {
            if (mob.getMainHandItem().is(ItemTags.AXES)) {
                if (door.is(BlockTags.WOODEN_DOORS)) return;
            }
            if (mob.getMainHandItem().is(ItemTags.PICKAXES)) {
                if (door.getBlock().toString().toLowerCase().contains("copper")) return;
            }
        }
        cir.setReturnValue(false);
    }
}

