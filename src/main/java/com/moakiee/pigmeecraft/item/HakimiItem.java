package com.moakiee.pigmeecraft.item;

import com.moakiee.pigmeecraft.registry.PigmeeSounds;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.LlamaSpit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** A reusable spitting Pigmee; sneaking keeps the normal doll placement interaction. */
public final class HakimiItem extends FumoBlockItem {
    public static final int COOLDOWN_TICKS = 10;

    public HakimiItem(Block block, Properties properties) {
        super(block, properties, "tooltip.pigmeecraft.hakimi_fumo");
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        return spit(level, player);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        return spit(context.getLevel(), player);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || player.isShiftKeyDown()) {
            return super.useOn(context);
        }
        return spit(context.getLevel(), player);
    }

    private InteractionResult spit(Level level, Player player) {
        if (player.getCooldowns().isOnCooldown(player.getMainHandItem())) {
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide()) {
            LlamaSpit spit = new LlamaSpit(EntityTypes.LLAMA_SPIT, level);
            spit.setOwner(player);
            spit.setPos(player.getX(), player.getEyeY() - 0.1, player.getZ());
            spit.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 1.5F, 1.0F);
            if (!level.addFreshEntity(spit)) {
                return InteractionResult.FAIL;
            }
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    PigmeeSounds.HAKIMI_HISS.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
            player.awardStat(Stats.ITEM_USED.get(this));
        }
        player.getCooldowns().addCooldown(new ItemStack(this), COOLDOWN_TICKS);
        return InteractionResult.SUCCESS;
    }
}
