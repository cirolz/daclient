package daclient;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.regex.*;

import com.google.gson.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

// Chi chay tren Windows voi app Spotify. Loi nhac co dong thoi gian lay tu lrclib.net
public class Lyrics extends Thread {
    private volatile TreeMap<Long, String> lines = new TreeMap<Long, String>();
    private volatile long played;
    private volatile boolean playing;

    Lyrics() { setDaemon(true); }

    @Override
    public void run() {
        String song = "";
        long last = System.currentTimeMillis();
        while (true) {
            try {
                Thread.sleep(500);
                long now = System.currentTimeMillis();
                if (playing) played += now - last;
                last = now;
                if (!DaClient.lyrics) continue;
                String title = spotifyTitle();
                playing = title.contains(" - ");
                if (playing && !title.equals(song)) {
                    song = title;
                    played = 0;
                    lines = new TreeMap<Long, String>();
                    lines = fetch(title);
                }
            } catch (Exception ex) {
                System.out.println("[DaClient] Lyrics: " + ex);
            }
        }
    }

    private String spotifyTitle() throws IOException {
        Process p = new ProcessBuilder("powershell", "-NoProfile", "-Command",
                "[Console]::OutputEncoding=[Text.Encoding]::UTF8;"
                + "(Get-Process Spotify -ErrorAction SilentlyContinue | Where-Object {$_.MainWindowTitle}).MainWindowTitle")
                .start();
        p.getOutputStream().close();
        BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), "UTF-8"));
        String s = r.readLine();
        r.close();
        return s == null ? "" : s.trim();
    }

    private TreeMap<Long, String> fetch(String title) throws IOException {
        String[] a = title.split(" - ", 2);
        URL url = new URL("https://lrclib.net/api/search?artist_name=" + URLEncoder.encode(a[0], "UTF-8")
                + "&track_name=" + URLEncoder.encode(a[1], "UTF-8"));
        HttpURLConnection c = (HttpURLConnection) url.openConnection();
        c.setRequestProperty("User-Agent", "DaClient/0.2");
        c.setConnectTimeout(5000);
        c.setReadTimeout(10000);
        TreeMap<Long, String> out = new TreeMap<Long, String>();
        JsonArray results = new JsonParser().parse(new InputStreamReader(c.getInputStream(), "UTF-8")).getAsJsonArray();
        Pattern pat = Pattern.compile("\\[(\\d+):(\\d+\\.\\d+)\\](.*)");
        for (JsonElement el : results) {
            JsonElement synced = el.getAsJsonObject().get("syncedLyrics");
            if (synced == null || synced.isJsonNull()) continue;
            for (String line : synced.getAsString().split("\n")) {
                Matcher m = pat.matcher(line);
                if (m.matches()) {
                    long ms = Long.parseLong(m.group(1)) * 60000 + (long) (Double.parseDouble(m.group(2)) * 1000);
                    out.put(ms, m.group(3).trim());
                }
            }
            break;
        }
        return out;
    }

    @SubscribeEvent
    public void onWorld(RenderWorldLastEvent e) {
        if (!DaClient.lyrics) return;
        Map.Entry<Long, String> now = lines.floorEntry(played);
        if (now == null) return;
        Minecraft mc = Minecraft.getMinecraft();
        FontRenderer f = mc.fontRendererObj;
        GlStateManager.pushMatrix();
        GlStateManager.rotate(-mc.getRenderManager().playerViewY, 0, 1, 0);
        GlStateManager.translate(0, 12, 30);
        GlStateManager.scale(-0.15F, -0.15F, 0.15F);
        GlStateManager.disableLighting();
        GlStateManager.disableDepth();
        GlStateManager.enableBlend();
        f.drawStringWithShadow(now.getValue(), -f.getStringWidth(now.getValue()) / 2, 0, -1);
        GlStateManager.enableDepth();
        GlStateManager.popMatrix();
    }
}
