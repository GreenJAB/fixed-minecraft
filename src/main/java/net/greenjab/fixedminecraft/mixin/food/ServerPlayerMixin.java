package net.greenjab.fixedminecraft.mixin.food;

import net.greenjab.fixedminecraft.FixedMinecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.greenjab.fixedminecraft.network.SyncHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin extends Entity
{
    public ServerPlayerMixin(EntityType<?> entityType, Level world)
    {
        super(entityType, world);
    }

    @Inject(at = @At("HEAD"), method = "tick")
    void onUpdate(CallbackInfo info)
    {
        ServerPlayer player = (ServerPlayer) (Object) this;
        SyncHandler.onPlayerUpdate(player);
    }

    @ModifyConstant(method = "checkMovementStatistics", constant = @Constant(floatValue = 0.01f, ordinal = 0))
    public float swimDrainsStamina(float constant) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        if (player.isAutoSpinAttack()) return 0;
        if (player.hasEffect(MobEffects.DOLPHINS_GRACE)) return 0;
        return 0.06f;
    }

    @ModifyConstant(method = "checkMovementStatistics", constant = @Constant(floatValue = 0.01f, ordinal = 2))
    public float walkSwimNoStamina(float constant) { return 0; }
    @ModifyConstant(method = "checkMovementStatistics", constant = @Constant(floatValue = 0.01f, ordinal = 4))
    public float walkSwimNoStamina2(float constant) { return 0; }

    @Inject(method = "tick", at = @At(value = "HEAD"))
    private void shieldDrainsStamina(CallbackInfo ci) {
        if (!FixedMinecraft.gameRules.use_stamina) return;
        ServerPlayer SPE = (ServerPlayer) (Object)this;
        if (SPE.isBlocking()) SPE.causeFoodExhaustion(0.03f);
        if (SPE.isUsingItem() && SPE.getUseItem().is(Items.BOW)) SPE.causeFoodExhaustion(0.03f);
    }

    @ModifyConstant(method = "jumpFromGround", constant = @Constant(floatValue = 0.05f))
    private float noStaminaNormalJump(float constant) {
        return 0;
    }

    @Inject(method = "swingAndResetAttackStrength", at = @At("TAIL"))
    private void missCooldown(InteractionHand hand, SwingAnimation animation, boolean sendToSwingingEntity, CallbackInfo ci) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        if (player.getLastHurtMobTimestamp() != this.tickCount) player.attackStrengthTicker = (int)(player.getCurrentItemAttackStrengthDelay()/2.0);
    }
}
