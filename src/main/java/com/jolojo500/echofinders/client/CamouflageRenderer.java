package com.jolojo500.echofinders.client;

import com.jolojo500.echofinders.EchoFindersMod;
import com.jolojo500.echofinders.event.MalekiumArmorEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/**
 * Draws a camouflaged player (full Malekium set, standing still) as a faint outline of their body.
 * <p>
 * The server marks such a player invisible, and the game would then draw no body but still draw the armor and
 * whatever is held. The game draws from a "render state", a list of facts copied from the player before every
 * frame. This class edits that list just before it is drawn.
 */
@EventBusSubscriber(modid = EchoFindersMod.MODID, value = Dist.CLIENT)
public class CamouflageRenderer {
    @SubscribeEvent
    public static void onRenderLiving(RenderLivingEvent.Pre<?, ?, ?> event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!(event.getRenderState() instanceof AvatarRenderState state) || !state.isInvisible || minecraft.level == null
                || !(minecraft.level.getEntity(state.id) instanceof Player player) || !MalekiumArmorEvents.looksCamouflaged(player)) {
            return;
        }
        // The game has a faint way of drawing an invisible body, for players the viewer is allowed to see
        // (invisible team mates). Saying "the viewer may see this one" is all the body needs.
        state.isInvisibleToPlayer = false;

        // Everything else that is normally still drawn on an invisible player comes off.
        state.headEquipment = ItemStack.EMPTY;
        state.chestEquipment = ItemStack.EMPTY;
        state.legsEquipment = ItemStack.EMPTY;
        state.feetEquipment = ItemStack.EMPTY;
        state.rightHandItemState.clear();
        state.leftHandItemState.clear();
        state.headItem.clear();
        state.heldOnHead.clear();
        state.wornHeadType = null;
        state.showCape = false;
        state.arrowCount = 0;
        state.stingerCount = 0;
        state.parrotOnLeftShoulder = null;
        state.parrotOnRightShoulder = null;
        state.nameTag = null;
        state.scoreText = null;
    }
}
