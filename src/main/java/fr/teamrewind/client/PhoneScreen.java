package fr.teamrewind.client;

import fr.teamrewind.ModSounds;
import fr.teamrewind.phone.PhoneProto;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * L'ecran du telephone : un telephone dessine au centre, avec une pile de pages (accueil, messages, contacts...).
 * Tout est en mode immediat : chaque page dessine et declare ses zones cliquables a chaque image. Le telephone est mis
 * a l'echelle pour tenir dans la fenetre, quelle que soit l'echelle d'interface du jeu.
 */
final class PhoneScreen extends Screen {
    static final int BW = 164;
    static final int BH = 300;
    static final int SX = 8;
    static final int SY = 18;
    static final int SW = 148;
    static final int SH = 262;
    static final int TOP = 12;
    static final int NAV = 16;
    static final int PW = SW;
    static final int PH = SH - TOP - NAV;

    private record Hit(int x, int y, int w, int h, Runnable action, boolean field) {}

    private record Modal(String text, Runnable yes) {}

    private final Deque<PhonePage> stack = new ArrayDeque<>();
    private final List<Hit> hits = new ArrayList<>();
    private final Deque<int[]> clips = new ArrayDeque<>();
    private float scale = 1.0F;
    private float ox;
    private float oy;
    private int hitDy = TOP;
    @Nullable
    TextField focus;
    @Nullable
    private Modal modal;
    /** Ouvre un autre ecran sans refermer le telephone (photo en plein ecran) : le code ne doit pas se reverrouiller. */
    static boolean keepUnlocked;

    PhoneScreen() {
        super(Component.literal("Team Rewind Phone"));
        if (ClientPhone.locked) {
            stack.push(new LockPage());
        } else {
            stack.push(new HomePage());
            ClientPhone.CallInfo c = ClientPhone.call;
            if (c != null && (c.view == PhoneProto.VIEW_INCOMING || c.view == PhoneProto.VIEW_OUTGOING || c.view == PhoneProto.VIEW_ACTIVE)) {
                stack.push(new CallPage());
            }
        }
    }

    // ================================================================== acces depuis le reste du client

    static void onSnapshot(boolean open) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (mc.screen instanceof PhoneScreen ps) {
            ps.dataChanged();
        } else if (open) {
            if (PhoneCamera.active) PhoneCamera.stop();
            mc.setScreen(new PhoneScreen());
        }
    }

    static void refresh() {
        if (Minecraft.getInstance().screen instanceof PhoneScreen ps) ps.page().refresh(ps);
    }

    static void onChatLoaded(String id, boolean older, int count) {
        if (Minecraft.getInstance().screen instanceof PhoneScreen ps) {
            if (ps.page() instanceof ChatPage cp && cp.chatId.equals(id)) cp.onLoaded(older, count);
            else ps.page().refresh(ps);
        }
    }

    static void onNewMessage(String chatId) {
        if (Minecraft.getInstance().screen instanceof PhoneScreen ps) {
            if (ps.page() instanceof ChatPage cp && cp.chatId.equals(chatId)) cp.onNew();
            else ps.page().refresh(ps);
        }
    }

    static void onCallChanged(@Nullable ClientPhone.CallInfo old) {
        if (!(Minecraft.getInstance().screen instanceof PhoneScreen ps)) return;
        ClientPhone.CallInfo c = ClientPhone.call;
        boolean live = c != null && (c.view == PhoneProto.VIEW_INCOMING || c.view == PhoneProto.VIEW_OUTGOING || c.view == PhoneProto.VIEW_ACTIVE);
        if (live && !(ps.page() instanceof CallPage)) ps.push(new CallPage());
        else if (!live && ps.page() instanceof CallPage) ps.pop();
        else ps.page().refresh(ps);
    }

    @Nullable
    String openChatId() {
        return stack.peek() instanceof ChatPage cp ? cp.chatId : null;
    }

    private void dataChanged() {
        if (ClientPhone.locked) {
            if (!(page() instanceof LockPage)) {
                stack.clear();
                stack.push(new LockPage());
            }
            return;
        }
        if (page() instanceof LockPage) {
            stack.clear();
            stack.push(new HomePage());
            return;
        }
        page().refresh(this);
    }

    // ================================================================== navigation

    PhonePage page() {
        PhonePage p = stack.peek();
        if (p == null) {
            p = new HomePage();
            stack.push(p);
        }
        return p;
    }

    void push(PhonePage p) {
        page().closed(this);
        focus = null;
        stack.push(p);
        p.opened(this);
    }

    void pop() {
        if (stack.size() <= 1) {
            if (!(page() instanceof HomePage)) goHome();
            return;
        }
        page().closed(this);
        stack.pop();
        focus = null;
        page().opened(this);
    }

    void goHome() {
        if (page() instanceof LockPage) return;
        page().closed(this);
        stack.clear();
        focus = null;
        PhonePage h = new HomePage();
        stack.push(h);
        h.opened(this);
        ClientPhone.CallInfo c = ClientPhone.call;
        if (c != null && (c.view == PhoneProto.VIEW_INCOMING || c.view == PhoneProto.VIEW_OUTGOING || c.view == PhoneProto.VIEW_ACTIVE)) {
            stack.push(new CallPage());
        }
    }

    void replaceTop(PhonePage p) {
        page().closed(this);
        stack.pop();
        focus = null;
        stack.push(p);
        p.opened(this);
    }

    void confirm(String text, Runnable yes) {
        modal = new Modal(text, yes);
    }

    // ================================================================== cycle de vie

    @Override
    protected void init() {
        super.init();
        page().opened(this);
    }

    @Override
    public void removed() {
        if (keepUnlocked) keepUnlocked = false;
        else ClientPhone.send(PhoneProto.C_CLOSE);
        if (VoiceRec.isRecording()) VoiceRec.cancel();
        VoiceRec.stopPlayback();
        page().closed(this);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        UiSound.play(ModSounds.PHONE_KEY, 0.7F, 0.8F);
        this.minecraft.setScreen(null);
    }

    // ================================================================== dessin

    private void layout() {
        float[] options = {2.0F, 1.75F, 1.5F, 1.25F, 1.0F, 0.85F, 0.7F, 0.6F, 0.5F};
        scale = options[options.length - 1];
        for (float o : options) {
            if (BH * o <= height - 6 && BW * o <= width - 6) {
                scale = o;
                break;
            }
        }
        ox = (width - BW * scale) / 2.0F;
        oy = (height - BH * scale) / 2.0F;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        layout();
        renderBackground(g);
        Fx.vignette(g, width, height, 0.0F, 0.0F, 0.0F, 0.72F);
        hits.clear();
        clips.clear();
        int lx = Math.round((mx - ox) / scale - SX);
        int ly = Math.round((my - oy) / scale - SY);

        g.pose().pushPose();
        g.pose().translate(ox, oy, 0.0F);
        g.pose().scale(scale, scale, 1.0F);
        drawBody(g);
        g.pose().translate((float) SX, (float) SY, 0.0F);
        drawScreen(g, lx, ly);
        g.pose().popPose();

        PhoneHud.render(g, font, width, height);
        super.render(g, mx, my, partial);
    }

    private void drawBody(GuiGraphics g) {
        Ui.round(g, -1, -1, BW + 2, BH + 2, 10, Fx.BLOOD_DARK);
        Ui.round(g, 0, 0, BW, BH, 9, 0xFF140E13);
        Ui.round(g, 2, 2, BW - 4, BH - 4, 8, 0xFF1A1218);
        Ui.round(g, BW / 2 - 15, 7, 30, 3, 1, 0xFF2A2026);
        g.fill(BW / 2 + 22, 7, BW / 2 + 25, 10, 0xFF2A1A22);
        Ui.round(g, BW / 2 - 16, BH - 11, 32, 3, 1, 0xFF3A2A33);
        Ui.round(g, SX - 2, SY - 2, SW + 4, SH + 4, 6, 0xFF050305);
        Fx.crack(g, 6, BH - 30, 4, 16, Ui.alpha(Fx.BLOOD_DARK, 0.9));
        Fx.crack(g, BW - 6, 12, 7, 12, Ui.alpha(Fx.BLOOD_DARK, 0.9));
    }

    private void drawScreen(GuiGraphics g, int mx, int my) {
        g.fill(0, 0, SW, SH, PhoneUi.BG);

        // la page, dans sa zone
        hitDy = TOP;
        g.pose().pushPose();
        g.pose().translate(0.0F, (float) TOP, 0.0F);
        clip(g, 0, 0, PW, PH);
        page().render(this, g, mx, my - TOP);
        unclip(g);
        g.pose().popPose();

        // barre d'etat et de navigation par-dessus
        hitDy = 0;
        drawStatus(g);
        drawNav(g, mx, my);
        Fx.vignette(g, SW, SH, 0.04F, 0.0F, 0.02F, 0.38F);

        if (modal != null) drawModal(g, mx, my);
    }

    private void drawStatus(GuiGraphics g) {
        g.fill(0, 0, SW, TOP, 0xFF08060A);
        g.drawString(font, ClientPhone.nowClock(), 4, 2, Ui.MUTED, false);
        // signal : quatre barres
        for (int i = 0; i < 4; i++) g.fill(SW - 22 + i * 4, TOP - 3 - i * 2, SW - 20 + i * 4, TOP - 2, i < 3 ? Ui.MUTED : Fx.BLOOD);
        ClientPhone.CallInfo c = ClientPhone.call;
        if (c != null && c.view == PhoneProto.VIEW_ACTIVE && !(page() instanceof CallPage)) {
            long secs = c.answeredAt > 0 ? (System.currentTimeMillis() - c.answeredAt) / 1000 : 0;
            String t = "☎ " + ClientPhone.duration(secs);
            g.drawString(font, t, (SW - font.width(t)) / 2, 2, Ui.GREEN, false);
        } else {
            String n = ClientPhone.pretty(ClientPhone.number);
            g.drawString(font, n, SW - 28 - font.width(n), 2, 0xFF5C5360, false);
        }
    }

    private void drawNav(GuiGraphics g, int mx, int my) {
        int y = SH - NAV;
        g.fill(0, y, SW, SH, 0xFF08060A);
        g.fill(0, y, SW, y + 1, PhoneUi.LINE);
        boolean canBack = stack.size() > 1;
        navButton(g, mx, my, 8, y, 40, NAV, PhoneUi.BACK, canBack, this::back);
        navButton(g, mx, my, SW / 2 - 20, y, 40, NAV, PhoneUi.HOME, true, this::goHome);
        if (ClientPhone.hasPin) navButton(g, mx, my, SW - 48, y, 40, NAV, PhoneUi.LOCK, true, () -> {
            ClientPhone.send(PhoneProto.C_CLOSE);
            ClientPhone.locked = true;
            dataChanged();
        });
    }

    private void navButton(GuiGraphics g, int mx, int my, int x, int y, int w, int h, int icon, boolean enabled, Runnable r) {
        boolean over = enabled && Ui.in(mx, my, x, y, w, h);
        int c = !enabled ? 0xFF3A3340 : over ? 0xFFFFF4E8 : Ui.MUTED;
        PhoneUi.icon(g, font, icon, x + w / 2, y + h / 2, c, 0xFF08060A);
        if (enabled) hit(x, y, w, h, r);
    }

    void back() {
        if (page() instanceof LockPage) return;
        if (stack.size() > 1) pop();
        else if (page() instanceof HomePage) onClose();
        else goHome();
    }

    private void drawModal(GuiGraphics g, int mx, int my) {
        hits.clear();
        clips.clear();
        g.fill(0, 0, SW, SH, 0xC0000000);
        List<String> lines = PhoneUi.wrap(font, modal.text(), SW - 40);
        int h = 20 + lines.size() * 10 + 30;
        int w = SW - 20;
        int x = 10;
        int y = (SH - h) / 2;
        Ui.round(g, x, y, w, h, 6, PhoneUi.PANEL);
        Fx.border(g, x, y, x + w, y + h, 1, Ui.alpha(Fx.BLOOD_DARK, 0.9));
        for (int i = 0; i < lines.size(); i++) g.drawCenteredString(font, lines.get(i), SW / 2, y + 10 + i * 10, Ui.TEXT);
        int by = y + h - 24;
        Modal m = modal;
        button(g, mx, my, x + 8, by, w / 2 - 12, 16, Tr.get("teamrewind.phone.cancel"), PhoneUi.PANEL2, () -> modal = null);
        button(g, mx, my, x + w / 2 + 4, by, w / 2 - 12, 16, Tr.get("teamrewind.phone.confirm"), Fx.BLOOD, () -> {
            modal = null;
            m.yes().run();
        });
    }

    // ================================================================== outils pour les pages

    /** Declare une zone cliquable (coordonnees de la page). */
    void hit(int x, int y, int w, int h, Runnable action) {
        addHit(x, y, w, h, action, false);
    }

    /** Zone cliquable qui donne le focus a un champ de saisie. */
    void fieldHit(int x, int y, int w, int h, Runnable action) {
        addHit(x, y, w, h, action, true);
    }

    private void addHit(int x, int y, int w, int h, Runnable action, boolean field) {
        int x0 = x;
        int y0 = y;
        int x1 = x + w;
        int y1 = y + h;
        int[] c = clips.peek();
        if (c != null) {
            x0 = Math.max(x0, c[0]);
            y0 = Math.max(y0, c[1]);
            x1 = Math.min(x1, c[0] + c[2]);
            y1 = Math.min(y1, c[1] + c[3]);
            if (x1 <= x0 || y1 <= y0) return;
        }
        hits.add(new Hit(x0, y0 + hitDy, x1 - x0, y1 - y0, action, field));
    }

    /** Limite le dessin (et les clics) a un rectangle de la page. */
    void clip(GuiGraphics g, int x, int y, int w, int h) {
        int[] c = clips.peek();
        int x0 = x;
        int y0 = y;
        int x1 = x + w;
        int y1 = y + h;
        if (c != null) {
            x0 = Math.max(x0, c[0]);
            y0 = Math.max(y0, c[1]);
            x1 = Math.min(x1, c[0] + c[2]);
            y1 = Math.min(y1, c[1] + c[3]);
        }
        clips.push(new int[] {x0, y0, Math.max(0, x1 - x0), Math.max(0, y1 - y0)});
        int top = hitDy == 0 ? 0 : TOP;
        int sx0 = (int) Math.floor(ox + (SX + x0) * scale);
        int sy0 = (int) Math.floor(oy + (SY + top + y0) * scale);
        int sx1 = (int) Math.ceil(ox + (SX + x1) * scale);
        int sy1 = (int) Math.ceil(oy + (SY + top + y1) * scale);
        g.enableScissor(sx0, sy0, Math.max(sx0, sx1), Math.max(sy0, sy1));
    }

    void unclip(GuiGraphics g) {
        if (clips.isEmpty()) return;
        clips.pop();
        g.disableScissor();
    }

    void button(GuiGraphics g, int mx, int my, int x, int y, int w, int h, String label, int bg, Runnable action) {
        boolean over = Ui.in(mx, my, x, y, w, h);
        Ui.round(g, x, y, w, h, 4, over ? Ui.shade(bg, 0.18) : bg);
        g.drawString(font, font.plainSubstrByWidth(label, w - 4), x + (w - Math.min(w - 4, font.width(label))) / 2, y + (h - 8) / 2 + 1, 0xFFF2EDE0, false);
        hit(x, y, w, h, action);
    }

    void iconButton(GuiGraphics g, int mx, int my, int x, int y, int w, int h, int icon, int bg, Runnable action) {
        boolean over = Ui.in(mx, my, x, y, w, h);
        Ui.round(g, x, y, w, h, 4, over ? Ui.shade(bg, 0.18) : bg);
        PhoneUi.icon(g, font, icon, x + w / 2, y + h / 2, 0xFFF2EDE0, bg);
        hit(x, y, w, h, action);
    }

    /** Barre d'en-tete d'une page : titre, et un bouton d'action a droite facultatif (icone &lt; 0 = aucun). */
    void header(GuiGraphics g, int mx, int my, String title, int rightIcon, @Nullable Runnable rightAction) {
        g.fill(0, 0, PW, 22, 0xFF120C11);
        g.fill(0, 21, PW, 22, PhoneUi.LINE);
        Fx.drips(g, 0, 0, PW, 5, Ui.alpha(Fx.BLOOD_DARK, 0.9), 7);
        String t = font.plainSubstrByWidth(title, PW - 56);
        g.drawString(font, t, 8, 8, Ui.TEXT, false);
        if (rightIcon >= 0 && rightAction != null) iconButton(g, mx, my, PW - 26, 3, 22, 16, rightIcon, PhoneUi.PANEL2, rightAction);
    }

    /** Champ de saisie : fond, texte, curseur ; un clic lui donne le focus. */
    void field(GuiGraphics g, int mx, int my, int x, int y, int w, int h, TextField tf, String placeholder) {
        boolean focused = focus == tf;
        Ui.round(g, x, y, w, h, 4, focused ? 0xFF2B1D25 : PhoneUi.PANEL);
        if (focused) Fx.border(g, x, y, x + w, y + h, 1, Ui.alpha(Fx.BLOOD, 0.8));
        tf.draw(g, font, x + 5, y + (h - 8) / 2, w - 10, Ui.TEXT, placeholder, focused);
        fieldHit(x, y, w, h, () -> focus = tf);
    }

    Font font() {
        return font;
    }

    // ================================================================== entrees

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return super.mouseClicked(mx, my, button);
        double lx = (mx - ox) / scale - SX;
        double ly = (my - oy) / scale - SY;
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (lx >= h.x() && lx < h.x() + h.w() && ly >= h.y() && ly < h.y() + h.h()) {
                if (!h.field()) {
                    focus = null;
                    UiSound.play(ModSounds.PHONE_KEY, 0.6F, 1.0F);
                }
                h.action().run();
                return true;
            }
        }
        focus = null;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (modal != null) return true;
        double lx = (mx - ox) / scale - SX;
        double ly = (my - oy) / scale - SY - TOP;
        return page().scroll(this, lx, ly, delta) || super.mouseScrolled(mx, my, delta);
    }

    @Override
    public boolean charTyped(char c, int mods) {
        if (modal != null) return true;
        if (focus != null) return focus.charTyped(c);
        if (page().typed(this, c)) return true;
        return super.charTyped(c, mods);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (modal != null) {
                modal = null;
                return true;
            }
            if (focus != null) {
                focus = null;
                return true;
            }
            onClose();
            return true;
        }
        if (modal != null) {
            if (key == GLFW.GLFW_KEY_ENTER) {
                Modal m = modal;
                modal = null;
                m.yes().run();
            }
            return true;
        }
        if (focus != null) {
            if (focus.keyPressed(key, mods)) return true;
        } else {
            if (Keys.PHONE.matches(key, scan)) {
                onClose();
                return true;
            }
            if (page().key(this, key)) return true;
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
                back();
                return true;
            }
        }
        return super.keyPressed(key, scan, mods);
    }
}
