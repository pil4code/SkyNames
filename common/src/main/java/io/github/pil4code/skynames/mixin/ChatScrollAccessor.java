package io.github.pil4code.skynames.mixin;

import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ChatComponent.class)
public interface ChatScrollAccessor {
    @Accessor("chatScrollbarPos")
    int skynames$getChatScrollbarPos();
}
