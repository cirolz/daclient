package daclient;

import java.lang.reflect.Field;
import java.util.*;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.model.*;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraftforge.client.IRenderHandler;
import net.minecraftforge.client.event.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.*;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.*;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

@Mod(modid = "daclient", name = "DaClient", version = "0.2", clientSideOnly = true)
public class DaClient {
    private final Minecraft mc = Minecraft.getMinecraft();
    private final Random rand = new Random();
    private final List<Long> clicks = new ArrayList<Long>();

    static final String[] FX = { "OFF", "FOOTSTEP", "CLOUD", "FLAME", "HEART", "PORTAL", "ENCHANTMENT_TABLE",
            "VILLAGER_HAPPY", "NOTE", "REDSTONE", "LAVA", "SNOWBALL", "SLIME", "CRIT", "CRIT_MAGIC",
            "SPELL_WITCH", "FIREWORKS_SPARK", "SPELL_MOB" };
    // {mau dinh troi, mau chan troi}
    static final int[][] SKIES = { null, {0x000010, 0x202050}, {0x1e3c72, 0xff9966}, {0x0f0c29, 0xff0099},
            {0x2980b9, 0xffffff}, {0x000000, 0x0f9b0f}, {0x42275a, 0x734b6d}, {0xff512f, 0xf09819},
            {0x8e2de2, 0x4a00e0}, {0x200122, 0x6f0000}, {0x00c6ff, 0x0072ff}, {0xee9ca7, 0xffdde1},
            {0x134e5e, 0x71b280}, {0x232526, 0x414345}, {0x0b486b, 0xf56217}, {0x000428, 0x00f2fe} };
    static final Block[] SKINS = { null, Blocks.glowstone, Blocks.sea_lantern, Blocks.diamond_block,
            Blocks.emerald_block, Blocks.gold_block, Blocks.iron_block, Blocks.lapis_block,
            Blocks.redstone_block, Blocks.quartz_block, Blocks.obsidian, Blocks.prismarine,
            Blocks.tnt, Blocks.bookshelf, Blocks.brick_block, Blocks.hay_block };

    static int trail = 1, aura, sky, skin, blur, crossSize = 5;
    static boolean fastPlace = true, autoClick = true, lyrics, noHitDelay = true, hudInfo = true, hudArmor = true, freeLook = true;
    static int cpsMin = 12, cpsMax = 16, crossColor;
    static final int[] COLORS = { 0xFFFFFFFF, 0xFFFF5555, 0xFF55FF55, 0xFF55FFFF, 0xFFFFFF55, 0xFFFF55FF };
    static final String[] COLOR_NAMES = { "Trang", "Do", "Xanh la", "Xanh duong", "Vang", "Hong" };

    private final KeyBinding menuKey = key("Mo menu", Keyboard.KEY_RSHIFT);
    private final KeyBinding freeLookKey = key("Free look (giu)", Keyboard.KEY_LMENU);
    private final KeyBinding clickKey = key("Auto click", Keyboard.KEY_H);

    private boolean looking;
    private float lockYaw, lockPitch, camYaw, camPitch;
    private int oldView, tick, blurTex = -1, blurW, blurH;
    private double clickAcc;
    private Field placeDelay, hitDelay;

    private static KeyBinding key(String name, int code) {
        return new KeyBinding(name, code, "DaClient");
    }

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent e) {
        MinecraftForge.EVENT_BUS.register(this); // phai som de bat ModelBakeEvent
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent e) {
        for (KeyBinding k : new KeyBinding[] { menuKey, freeLookKey, clickKey }) ClientRegistry.registerKeyBinding(k);
        placeDelay = ReflectionHelper.findField(Minecraft.class, "rightClickDelayTimer", "field_71467_ac");
        hitDelay = ReflectionHelper.findField(Minecraft.class, "leftClickCounter", "field_71429_W");
        Lyrics lyr = new Lyrics();
        MinecraftForge.EVENT_BUS.register(lyr);
        lyr.start();
    }

    // Doi hinh khoi len: khoi that van la len, chi doi cach ve tren may ban
    @SubscribeEvent
    public void onBake(ModelBakeEvent e) {
        for (EnumDyeColor c : EnumDyeColor.values()) {
            ModelResourceLocation loc = new ModelResourceLocation(c.getName() + "_wool", "normal");
            IBakedModel original = e.modelRegistry.getObject(loc);
            if (original != null) e.modelRegistry.putObject(loc, new Swap(original));
        }
    }

    static class Swap implements IBakedModel {
        private final IBakedModel original;
        Swap(IBakedModel original) { this.original = original; }
        private IBakedModel m() {
            return SKINS[skin] == null ? original : Minecraft.getMinecraft().getBlockRendererDispatcher()
                    .getBlockModelShapes().getModelForState(SKINS[skin].getDefaultState());
        }
        public List<BakedQuad> getFaceQuads(EnumFacing f) { return m().getFaceQuads(f); }
        public List<BakedQuad> getGeneralQuads() { return m().getGeneralQuads(); }
        public boolean isAmbientOcclusion() { return m().isAmbientOcclusion(); }
        public boolean isGui3d() { return m().isGui3d(); }
        public boolean isBuiltInRenderer() { return false; }
        public TextureAtlasSprite getParticleTexture() { return m().getParticleTexture(); }
        public ItemCameraTransforms getItemCameraTransforms() { return original.getItemCameraTransforms(); }
    }

    @SubscribeEvent
    public void onKey(InputEvent.KeyInputEvent e) {
        if (menuKey.isPressed()) mc.displayGuiScreen(new Menu());
        if (clickKey.isPressed()) autoClick = !autoClick;
    }

    @SubscribeEvent
    public void onMouse(MouseEvent e) {
        if (e.button == 0 && e.buttonstate) clicks.add(System.currentTimeMillis());
    }

    private void particle(int i, double x, double y, double z) {
        if (i > 0) mc.theWorld.spawnParticle(EnumParticleTypes.valueOf(FX[i]), x, y, z, 0, 0, 0);
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.START || mc.thePlayer == null || mc.theWorld == null) return;
        tick++;
        try {
            if (noHitDelay) hitDelay.setInt(mc, 0);
            if (fastPlace) placeDelay.setInt(mc, 0);
        } catch (IllegalAccessException ex) {
            throw new RuntimeException(ex);
        }

        // 20 tick/giay: cong don de ra trung binh 12-16 CPS
        if (autoClick && mc.currentScreen == null && mc.gameSettings.keyBindAttack.isKeyDown()) {
            clickAcc += (cpsMin + rand.nextInt(cpsMax - cpsMin + 1)) / 20.0;
            if (clickAcc >= 1) {
                clickAcc -= 1;
                KeyBinding.onTick(mc.gameSettings.keyBindAttack.getKeyCode());
                clicks.add(System.currentTimeMillis());
            }
        }

        double x = mc.thePlayer.posX, y = mc.thePlayer.posY, z = mc.thePlayer.posZ;
        double a = tick * 0.3;
        particle(aura, x + Math.cos(a), y + 1, z + Math.sin(a));
        particle(aura, x - Math.cos(a), y + 1, z - Math.sin(a));
        double dx = x - mc.thePlayer.prevPosX, dz = z - mc.thePlayer.prevPosZ;
        if (dx * dx + dz * dz > 0.01) {
            particle(trail, x + rand.nextDouble() * 0.3 - 0.15, y + 0.05, z + rand.nextDouble() * 0.3 - 0.15);
        }

        mc.theWorld.provider.setSkyRenderer(sky == 0 ? null : skyRenderer);
    }

    private final IRenderHandler skyRenderer = new IRenderHandler() {
        @Override
        public void render(float pt, WorldClient world, Minecraft mc) {
            if (sky == 0) return;
            int top = SKIES[sky][0], low = SKIES[sky][1];
            GlStateManager.disableTexture2D();
            GlStateManager.disableFog();
            GlStateManager.disableAlpha();
            GlStateManager.disableCull();
            GlStateManager.depthMask(false);
            GlStateManager.shadeModel(GL11.GL_SMOOTH);
            Tessellator t = Tessellator.getInstance();
            WorldRenderer w = t.getWorldRenderer();
            w.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
            int[][] c = { {-100, -100}, {100, -100}, {100, 100}, {-100, 100} };
            for (int i = 0; i < 4; i++) {
                int[] p = c[i], q = c[(i + 1) % 4];
                v(w, p[0], -100, p[1], low); v(w, q[0], -100, q[1], low);
                v(w, q[0], 100, q[1], top); v(w, p[0], 100, p[1], top);
            }
            for (int[] p : c) v(w, p[0], 100, p[1], top);
            for (int[] p : c) v(w, p[0], -100, p[1], low);
            t.draw();
            GlStateManager.shadeModel(GL11.GL_FLAT);
            GlStateManager.depthMask(true);
            GlStateManager.enableCull();
            GlStateManager.enableAlpha();
            GlStateManager.enableFog();
            GlStateManager.enableTexture2D();
        }
        private void v(WorldRenderer w, int x, int y, int z, int rgb) {
            w.pos(x, y, z).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 255).endVertex();
        }
    };

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent e) {
        if (mc.thePlayer == null) return;
        boolean held = freeLook && mc.currentScreen == null && freeLookKey.isKeyDown();
        if (held && !looking) {
            lockYaw = camYaw = mc.thePlayer.rotationYaw;
            lockPitch = camPitch = mc.thePlayer.rotationPitch;
            oldView = mc.gameSettings.thirdPersonView;
            mc.gameSettings.thirdPersonView = 1;
            looking = true;
        } else if (!held && looking) {
            mc.gameSettings.thirdPersonView = oldView;
            looking = false;
        }
    }

    @SubscribeEvent
    public void onCamera(EntityViewRenderEvent.CameraSetup e) {
        if (!looking) return;
        camYaw += mc.thePlayer.rotationYaw - lockYaw;
        camPitch = Math.max(-90, Math.min(90, camPitch + mc.thePlayer.rotationPitch - lockPitch));
        mc.thePlayer.rotationYaw = mc.thePlayer.prevRotationYaw = lockYaw;
        mc.thePlayer.rotationPitch = mc.thePlayer.prevRotationPitch = lockPitch;
        e.yaw = camYaw + 180;
        e.pitch = camPitch;
    }

    // Motion blur: ve chong khung hinh truoc len khung hinh hien tai
    private void motionBlur(ScaledResolution r) {
        if (blur == 0) { blurW = 0; return; }
        if (blurTex < 0) blurTex = GL11.glGenTextures();
        GlStateManager.bindTexture(blurTex);
        if (blurW == mc.displayWidth && blurH == mc.displayHeight) {
            GlStateManager.enableBlend();
            GlStateManager.disableAlpha();
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
            GlStateManager.color(1, 1, 1, 0.2F + blur * 0.18F);
            int w = r.getScaledWidth(), h = r.getScaledHeight();
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glTexCoord2f(0, 1); GL11.glVertex2f(0, 0);
            GL11.glTexCoord2f(0, 0); GL11.glVertex2f(0, h);
            GL11.glTexCoord2f(1, 0); GL11.glVertex2f(w, h);
            GL11.glTexCoord2f(1, 1); GL11.glVertex2f(w, 0);
            GL11.glEnd();
            GlStateManager.color(1, 1, 1, 1);
            GlStateManager.enableAlpha();
        }
        blurW = mc.displayWidth;
        blurH = mc.displayHeight;
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glCopyTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGB, 0, 0, blurW, blurH, 0);
    }

    @SubscribeEvent
    public void onOverlay(RenderGameOverlayEvent.Pre e) {
        ScaledResolution r = new ScaledResolution(mc);
        if (e.type == RenderGameOverlayEvent.ElementType.ALL) motionBlur(r);
        if (e.type != RenderGameOverlayEvent.ElementType.CROSSHAIRS) return;
        e.setCanceled(true);
        int x = r.getScaledWidth() / 2, y = r.getScaledHeight() / 2;
        Gui.drawRect(x - crossSize, y, x + crossSize + 1, y + 1, COLORS[crossColor]);
        Gui.drawRect(x, y - crossSize, x + 1, y + crossSize + 1, COLORS[crossColor]);
    }

    @SubscribeEvent
    public void onHud(RenderGameOverlayEvent.Post e) {
        if (e.type != RenderGameOverlayEvent.ElementType.ALL || mc.thePlayer == null) return;
        long now = System.currentTimeMillis();
        while (!clicks.isEmpty() && now - clicks.get(0) > 1000) clicks.remove(0);
        if (hudInfo) mc.fontRendererObj.drawStringWithShadow("FPS: " + Minecraft.getDebugFPS() + "  CPS: " + clicks.size()
                + (autoClick ? "  [AUTO]" : ""), 4, 4, -1);
        int y = 16;
        for (int slot = 4; slot >= 1 && hudArmor; slot--) {
            ItemStack s = mc.thePlayer.getEquipmentInSlot(slot);
            if (s == null) continue;
            RenderHelper.enableGUIStandardItemLighting();
            mc.getRenderItem().renderItemAndEffectIntoGUI(s, 4, y);
            mc.getRenderItem().renderItemOverlays(mc.fontRendererObj, s, 4, y);
            RenderHelper.disableStandardItemLighting();
            y += 18;
        }
    }

    static class Menu extends GuiScreen {
        private int tab;
        private final String[] tabs = { "Vet", "Aura", "Sky", "Khoi len", "Khac" };

        private static String on(boolean b) { return b ? "BAT" : "TAT"; }

        private String[] items() {
            if (tab < 2) return FX;
            if (tab == 4) return new String[] { "Fast place: " + on(fastPlace), "Auto click: " + on(autoClick),
                    "CPS thap nhat: " + cpsMin, "CPS cao nhat: " + cpsMax,
                    "Motion blur: " + blur, "Co tam ngam: " + crossSize, "Mau tam ngam: " + COLOR_NAMES[crossColor],
                    "Loi nhac: " + on(lyrics), "No hit delay: " + on(noHitDelay), "HUD FPS/CPS: " + on(hudInfo),
                    "HUD giap: " + on(hudArmor), "Free look: " + on(freeLook) };
            String[] s = new String[tab == 2 ? SKIES.length : SKINS.length];
            for (int i = 0; i < s.length; i++) {
                s[i] = i == 0 ? "OFF" : tab == 2 ? "Sky " + i : SKINS[i].getLocalizedName();
            }
            return s;
        }

        @Override
        public void initGui() {
            buttonList.clear();
            for (int i = 0; i < tabs.length; i++) {
                buttonList.add(new GuiButton(100 + i, width / 2 - 155 + i * 62, 10, 60, 20, tabs[i]));
            }
            String[] s = items();
            int sel = tab == 0 ? trail : tab == 1 ? aura : tab == 2 ? sky : tab == 3 ? skin : -1;
            for (int i = 0; i < s.length; i++) {
                buttonList.add(new GuiButton(i, width / 2 - 155 + i % 2 * 156, 36 + i / 2 * 22, 154, 20,
                        (i == sel ? "> " : "") + s[i]));
            }
        }

        @Override
        protected void actionPerformed(GuiButton b) {
            int i = b.id;
            if (i >= 100) tab = i - 100;
            else if (tab == 0) trail = i;
            else if (tab == 1) aura = i;
            else if (tab == 2) sky = i;
            else if (tab == 3) { skin = i; mc.renderGlobal.loadRenderers(); }
            else {
                switch (i) {
                    case 0: fastPlace = !fastPlace; break;
                    case 1: autoClick = !autoClick; break;
                    case 2: cpsMin = cpsMin >= cpsMax ? 1 : cpsMin + 1; break;
                    case 3: cpsMax = cpsMax >= 20 ? cpsMin : cpsMax + 1; break;
                    case 4: blur = (blur + 1) % 4; break;
                    case 5: crossSize = crossSize >= 11 ? 3 : crossSize + 2; break;
                    case 6: crossColor = (crossColor + 1) % COLORS.length; break;
                    case 7: lyrics = !lyrics; break;
                    case 8: noHitDelay = !noHitDelay; break;
                    case 9: hudInfo = !hudInfo; break;
                    case 10: hudArmor = !hudArmor; break;
                    case 11: freeLook = !freeLook; break;
                }
            }
            initGui();
        }

        @Override
        public void drawScreen(int x, int y, float pt) {
            drawDefaultBackground();
            super.drawScreen(x, y, pt);
        }

        @Override
        public boolean doesGuiPauseGame() { return false; }
    }
}
