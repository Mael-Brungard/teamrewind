package fr.teamrewind.client;

import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Une photo en plein ecran (clic ou Echap pour revenir au telephone). */
final class PhotoViewScreen extends Screen {
    @Nullable
    private final Screen parent;
    private final long id;

    PhotoViewScreen(@Nullable Screen parent, long id) {
        super(Component.literal("Photo"));
        this.parent = parent;
        this.id = id;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        ResourceLocation rl = PhoneTex.get(id);
        int[] sz = PhoneTex.size(id);
        if (rl != null && sz[0] > 0) {
            float k = Math.min((width - 24) / (float) sz[0], (height - 30) / (float) sz[1]);
            int iw = Math.round(sz[0] * k);
            int ih = Math.round(sz[1] * k);
            int x = (width - iw) / 2;
            int y = (height - ih) / 2;
            Ui.round(g, x - 4, y - 4, iw + 8, ih + 8, 3, 0xFF120C10);
            Fx.border(g, x - 4, y - 4, x + iw + 4, y + ih + 4, 1, Fx.BLOOD_DARK);
            g.blit(rl, x, y, iw, ih, 0.0F, 0.0F, sz[0], sz[1], sz[0], sz[1]);
        } else {
            g.drawCenteredString(font, "…", width / 2, height / 2, Ui.MUTED);
        }
        g.drawCenteredString(font, Tr.get("teamrewind.phone.photo.back"), width / 2, height - 14, Ui.MUTED);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        onClose();
        return true;
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
