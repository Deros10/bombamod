package bomba;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public class BombaMod implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Config.load();
        KeyMapping key = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "Otwórz Bomba Mod", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, "Bomba Mod"));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (key.consumeClick()) {
                if (mc.screen == null) mc.setScreen(new BombaScreen());
            }
        });
    }
}
