package net.greenjab.fixedminecraft.mixin.mobs;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.greenjab.fixedminecraft.registry.registries.GameRuleRegistry;
import net.greenjab.fixedminecraft.registry.registries.ItemRegistry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Bucketable;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRule;
import org.jspecify.annotations.NonNull;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Allay.class)
public abstract class AllayMixin extends PathfinderMob implements Bucketable {
    @Shadow
    public abstract void dropEquipment(@NonNull ServerLevel level);

    public AllayMixin(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    @ModifyExpressionValue(method = "wantsToPickUp", at = @At(value = "FIELD", target = "Lnet/minecraft/world/level/gamerules/GameRules;MOB_GRIEFING:Lnet/minecraft/world/level/gamerules/GameRule;", opcode = Opcodes.GETSTATIC))
    public GameRule<Boolean> passiveMobGriefing(GameRule<Boolean> original) {
        return GameRuleRegistry.PEACEFUL_MOB_GRIEFING;
    }

    @Inject(method = "mobInteract", at = @At(value = "HEAD"), cancellable = true)
    public void bucket(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        if (!player.isShiftKeyDown()) Bucketable.bucketMobPickup(player, hand, this).ifPresent(cir::setReturnValue);
    }

    @WrapOperation(method = "allayConsidersItemEqual", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isSameItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean bundleCheck(ItemStack a, ItemStack b, Operation<Boolean> original) {
        if (a.getComponents().has(DataComponents.BUNDLE_CONTENTS)) {
            BundleContents bundle = a.getComponents().get(DataComponents.BUNDLE_CONTENTS);
            if (bundle == null || bundle.isEmpty()) return original.call(a, b);
            for (ItemStackTemplate item : bundle.items()) {
                if (item.is(b.getItem())) {
                    return true;
                }
            }
        }
        return original.call(a, b);
    }

    @Override public void setFromBucket(final boolean fromBucket) {}
    @Override public void saveToBucketTag(final @NonNull ItemStack bucket) {Bucketable.saveDefaultDataToBucketTag(this, bucket);}
    @Override public void loadFromBucketTag(final @NonNull CompoundTag tag) {Bucketable.loadDefaultDataFromBucketTag(this, tag);}
    @Override public @NonNull ItemStack getBucketItemStack() {return new ItemStack(ItemRegistry.ALLAY_BUCKET);}
    @Override public @NonNull SoundEvent getPickupSound() {return SoundEvents.BUCKET_EMPTY_SULFUR_CUBE;}
    @Override public boolean canBePickedUpWithBucket(final ItemStack itemStack) {return itemStack.getItem() == Items.BUCKET;}
}

