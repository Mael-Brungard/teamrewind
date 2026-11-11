package fr.teamrewind.client;

import fr.teamrewind.phone.PhoneProto;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** La galerie : les photos prises avec le telephone. Avec {@code pickChat} : on choisit celle a envoyer dans cette conversation. */
final class GalleryPage extends PhonePage {
    @Nullable
    private final String pickChat;
    private boolean favOnly;
    private final Scroller scroll = new Scroller();

    GalleryPage(@Nullable String pickChat, long reserved) {
        this.pickChat = pickChat;
    }

    @Override
    String title() {
        return Tr.get(pickChat != null ? "teamrewind.phone.gallery.pick" : "teamrewind.phone.app.gallery");
    }

    /** Dessine une image en remplissant le rectangle (recadree au centre, sans deformation). */
    static void cover(GuiGraphics g, ResourceLocation rl, int x, int y, int w, int h, int tw, int th) {
        if (tw <= 0 || th <= 0) return;
        float k = Math.max(w / (float) tw, h / (float) th);
        int sw = Math.min(tw, Math.round(w / k));
        int sh = Math.min(th, Math.round(h / k));
        g.blit(rl, x, y, w, h, (tw - sw) / 2.0F, (th - sh) / 2.0F, sw, sh, tw, th);
    }

    @Override
    void render(PhoneScreen s, GuiGraphics g, int mx, int my) {
        var f = s.font();
        int w = PhoneScreen.PW;
        s.header(g, mx, my, title() + " (" + ClientPhone.photos.size() + ")", pickChat == null ? PhoneUi.CAMERA : -1, pickChat == null ? () -> {
            PhoneCamera.start();
            s.onClose();
        } : null);

        int tabW = (w - 20) / 2;
        s.button(g, mx, my, 8, 26, tabW, 16, Tr.get("teamrewind.phone.gallery.all"), favOnly ? PhoneUi.PANEL : Fx.BLOOD, () -> favOnly = false);
        s.button(g, mx, my, 12 + tabW, 26, tabW, 16, "★ " + Tr.get("teamrewind.phone.gallery.favorites"), favOnly ? Fx.BLOOD : PhoneUi.PANEL, () -> favOnly = true);

        List<ClientPhone.PhotoInfo> shown = new ArrayList<>();
        for (ClientPhone.PhotoInfo p : ClientPhone.photos) if (!favOnly || p.fav) shown.add(p);
        int top = 46;
        int viewH = PhoneScreen.PH - top;
        if (shown.isEmpty()) {
            g.drawCenteredString(f, Tr.get(favOnly ? "teamrewind.phone.gallery.no_fav" : "teamrewind.phone.gallery.empty"), w / 2, top + 40, Ui.MUTED);
            if (!favOnly) g.drawCenteredString(f, Tr.get("teamrewind.phone.gallery.empty2"), w / 2, top + 54, PhoneUi.DIM);
            return;
        }
        int cols = 3;
        int gap = 3;
        int cw = (w - 8 - gap * (cols - 1)) / cols;
        int ch = 36;
        int rows = (shown.size() + cols - 1) / cols;
        scroll.layout(rows * (ch + gap), viewH);
        s.clip(g, 0, top, w, viewH);
        for (int i = 0; i < shown.size(); i++) {
            ClientPhone.PhotoInfo p = shown.get(i);
            int x = 4 + (i % cols) * (cw + gap);
            int y = top + (i / cols) * (ch + gap) - (int) scroll.offset;
            if (y + ch < top || y > top + viewH) continue;
            ResourceLocation rl = PhoneTex.get(p.id);
            if (rl != null) cover(g, rl, x, y, cw, ch, p.w, p.h);
            else {
                g.fill(x, y, x + cw, y + ch, 0xFF160F14);
                g.drawCenteredString(f, PhoneTex.failed(p.id) ? "?" : "…", x + cw / 2, y + ch / 2 - 4, PhoneUi.DIM);
            }
            if (p.fav) g.drawString(f, "★", x + 2, y + 1, Ui.GOLD, false);
            if (Ui.in(mx, my, x, y, cw, ch) && my >= top) Fx.border(g, x, y, x + cw, y + ch, 1, Fx.BLOOD_BRIGHT);
            final long id = p.id;
            s.hit(x, y, cw, ch, () -> {
                if (pickChat != null) {
                    ClientPhone.send(PhoneProto.C_SEND_PHOTO, b -> {
                        b.writeUtf(pickChat, 48);
                        b.writeLong(id);
                    });
                    s.pop();
                } else {
                    s.push(new PhotoPage(id, true));
                }
            });
        }
        s.unclip(g);
        ChatsPage.drawBar(g, scroll, w, top, viewH);
    }

    @Override
    boolean scroll(PhoneScreen s, double mx, double my, double delta) {
        scroll.wheel(delta);
        return true;
    }
}
