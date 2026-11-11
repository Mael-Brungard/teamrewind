package fr.teamrewind.client;

import fr.teamrewind.phone.PhoneProto;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Une photo en grand, avec ses actions (favori, envoyer, supprimer, agrandir). */
final class PhotoPage extends PhonePage {
    private final long id;
    private final boolean inGallery;

    PhotoPage(long id, boolean inGallery) {
        this.id = id;
        this.inGallery = inGallery;
    }

    @Override
    String title() {
        return Tr.get("teamrewind.phone.photo.title");
    }

    private ClientPhone.PhotoInfo info() {
        for (ClientPhone.PhotoInfo p : ClientPhone.photos) if (p.id == id) return p;
        return null;
    }

    @Override
    void refresh(PhoneScreen s) {
        if (inGallery && info() == null) {
            PhoneTex.forget(id);
            s.pop(); // supprimee
        }
    }

    @Override
    void render(PhoneScreen s, GuiGraphics g, int mx, int my) {
        var f = s.font();
        int w = PhoneScreen.PW;
        s.header(g, mx, my, title(), -1, null);
        ClientPhone.PhotoInfo info = info();
        ResourceLocation rl = PhoneTex.get(id);
        int[] sz = PhoneTex.size(id);
        int boxW = w - 12;
        int boxH = 130;
        if (rl != null && sz[0] > 0) {
            float k = Math.min(boxW / (float) sz[0], boxH / (float) sz[1]);
            int iw = Math.round(sz[0] * k);
            int ih = Math.round(sz[1] * k);
            int x = (w - iw) / 2;
            int y = 28 + (boxH - ih) / 2;
            Ui.round(g, x - 2, y - 2, iw + 4, ih + 4, 2, 0xFF2A1A20);
            g.blit(rl, x, y, iw, ih, 0.0F, 0.0F, sz[0], sz[1], sz[0], sz[1]);
            s.hit(x, y, iw, ih, () -> {
                PhoneScreen.keepUnlocked = true;
                Minecraft.getInstance().setScreen(new PhotoViewScreen(Minecraft.getInstance().screen, id));
            });
        } else {
            g.fill(6, 28, w - 6, 28 + boxH, 0xFF160F14);
            g.drawCenteredString(f, PhoneTex.failed(id) ? Tr.get("teamrewind.phone.photo.missing") : "…", w / 2, 28 + boxH / 2 - 4, PhoneUi.DIM);
        }
        int y = 28 + boxH + 6;
        if (info != null) {
            String when = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.ROOT).format(new Date(info.time));
            g.drawCenteredString(f, when, w / 2, y, Ui.MUTED);
            y += 14;
            int bw = (w - 20) / 3;
            s.iconButton(g, mx, my, 8, y, bw, 20, PhoneUi.STAR, info.fav ? 0xFF6B5A1A : PhoneUi.PANEL2, () -> ClientPhone.sendLong(PhoneProto.C_PHOTO_FAV, id));
            s.iconButton(g, mx, my, 10 + bw, y, bw, 20, PhoneUi.SEND, PhoneUi.PANEL2, () -> s.push(new ChatsPage(id)));
            s.iconButton(g, mx, my, 12 + 2 * bw, y, bw, 20, PhoneUi.TRASH, Fx.BLOOD_DARK, () ->
                    s.confirm(Tr.get("teamrewind.phone.photo.delete_ask"), () -> ClientPhone.sendLong(PhoneProto.C_PHOTO_DEL, id)));
        } else {
            g.drawCenteredString(f, Tr.get("teamrewind.phone.photo.received"), w / 2, y, PhoneUi.DIM);
        }
    }
}
