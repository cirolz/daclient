package daclient;

import java.io.IOException;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod(modid = "daclientviewer", name = "DaClient Armor Viewer", version = "1.0", clientSideOnly = true)
public class ArmorViewer {

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onMouse(MouseEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        // button 1 = chuột phải
        if (event.button != 1 || !event.buttonstate) return;
        if (mc.thePlayer == null || mc.currentScreen != null || !mc.thePlayer.isSneaking()) return;
        if (mc.objectMouseOver == null || !(mc.objectMouseOver.entityHit instanceof EntityPlayer)) return;

        event.setCanceled(true);
        mc.displayGuiScreen(new ViewerGui((EntityPlayer) mc.objectMouseOver.entityHit));
    }

    static class ViewerGui extends GuiScreen {
        private final EntityPlayer target;

        ViewerGui(EntityPlayer target) {
            this.target = target;
        }

        @Override
        public void drawScreen(int mouseX, int mouseY, float partialTicks) {
            drawDefaultBackground();
            int x = width / 2 - 110;
            int y = 30;
            drawCenteredString(fontRendererObj, target.getName(), width / 2, 12, 0xFFFFFF);

            // 4 = mũ, 3 = áo, 2 = quần, 1 = giày, 0 = đồ đang cầm
            for (int slot = 4; slot >= 0; slot--) {
                ItemStack stack = target.getEquipmentInSlot(slot);
                if (stack == null) continue;

                RenderHelper.enableGUIStandardItemLighting();
                itemRender.renderItemAndEffectIntoGUI(stack, x, y);
                itemRender.renderItemOverlays(fontRendererObj, stack, x, y);
                RenderHelper.disableStandardItemLighting();
                GlStateManager.disableLighting();

                drawString(fontRendererObj, stack.getDisplayName(), x + 24, y, 0xFFFFFF);
                int line = y + 10;
                for (Map.Entry<Integer, Integer> e : EnchantmentHelper.getEnchantments(stack).entrySet()) {
                    Enchantment ench = Enchantment.getEnchantmentById(e.getKey());
                    if (ench == null) continue;
                    drawString(fontRendererObj, ench.getTranslatedName(e.getValue()), x + 24, line, 0x55FFFF);
                    line += 10;
                }
                y = Math.max(y + 22, line + 4);
            }
            super.drawScreen(mouseX, mouseY, partialTicks);
        }

        @Override
        protected void keyTyped(char typedChar, int keyCode) throws IOException {
            // Esc hoặc phím mở túi đồ để đóng
            if (keyCode == 1 || keyCode == mc.gameSettings.keyBindInventory.getKeyCode()) {
                mc.displayGuiScreen(null);
            }
        }

        @Override
        public boolean doesGuiPauseGame() {
            return false;
        }
    }
}
