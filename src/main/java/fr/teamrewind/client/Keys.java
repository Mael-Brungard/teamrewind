package fr.teamrewind.client;

import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public final class Keys {
    private Keys() {}

    public static final String CATEGORY = "key.categories.teamrewind";

    public static final KeyMapping VOTE = new KeyMapping("key.teamrewind.vote", GLFW.GLFW_KEY_K, CATEGORY);
    public static final KeyMapping REPLAY = new KeyMapping("key.teamrewind.replay", GLFW.GLFW_KEY_R, CATEGORY);
    public static final KeyMapping SLOWMO = new KeyMapping("key.teamrewind.slowmo", GLFW.GLFW_KEY_B, CATEGORY);
    public static final KeyMapping CAMERA = new KeyMapping("key.teamrewind.camera", GLFW.GLFW_KEY_C, CATEGORY);
    public static final KeyMapping STATS = new KeyMapping("key.teamrewind.stats", GLFW.GLFW_KEY_H, CATEGORY);
    public static final KeyMapping FILTER = new KeyMapping("key.teamrewind.filter", GLFW.GLFW_KEY_V, CATEGORY);
    public static final KeyMapping HUD = new KeyMapping("key.teamrewind.hud", GLFW.GLFW_KEY_G, CATEGORY);
    public static final KeyMapping PHONE = new KeyMapping("key.teamrewind.phone", GLFW.GLFW_KEY_N, CATEGORY);
    public static final KeyMapping PHONE_HANGUP = new KeyMapping("key.teamrewind.phone_hangup", GLFW.GLFW_KEY_M, CATEGORY);
}
