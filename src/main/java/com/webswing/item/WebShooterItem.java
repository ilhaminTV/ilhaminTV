package com.webswing.item;

import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.function.BiConsumer;

public class WebShooterItem extends Item {
    /** Lo rellena el lado cliente; así este archivo no depende de clases de cliente. */
    public static BiConsumer<Player, InteractionHand> clientFire = (player, hand) -> {};

    public WebShooterItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide) clientFire.accept(player, hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.webswing.web_shooter.tip1").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.webswing.web_shooter.tip2").withStyle(ChatFormatting.DARK_GRAY));
    }
}
