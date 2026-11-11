package fr.teamrewind.client;

/** Defilement vertical d'une liste : decalage en pixels, molette, barre fine. */
final class Scroller {
    float offset;
    private float content;
    private float view;

    void layout(float contentHeight, float viewHeight) {
        content = contentHeight;
        view = viewHeight;
        offset = Math.max(0.0F, Math.min(max(), offset));
    }

    float max() {
        return Math.max(0.0F, content - view);
    }

    void wheel(double delta) {
        offset = Math.max(0.0F, Math.min(max(), offset - (float) delta * 18.0F));
    }

    void toTop() {
        offset = 0.0F;
    }

    void toBottom() {
        offset = max();
    }

    /** Position et hauteur de la poignee dans une piste de hauteur {@code track}. */
    int[] handle(int track) {
        if (max() <= 0.0F) return null;
        int hh = Math.max(10, (int) (track * (view / content)));
        int hy = (int) ((track - hh) * (offset / max()));
        return new int[] {hy, hh};
    }
}
