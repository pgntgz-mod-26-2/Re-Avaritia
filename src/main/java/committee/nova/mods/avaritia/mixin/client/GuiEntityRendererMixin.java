package committee.nova.mods.avaritia.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import committee.nova.mods.avaritia.client.AvaritiaClient;
import net.minecraft.client.gui.render.pip.GuiEntityRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.gui.pip.GuiEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiEntityRenderer.class)
public abstract class GuiEntityRendererMixin {
    @Inject(method = "renderToTexture", at = @At("HEAD"))
    private void avaritia$beginInventoryEntityRender(GuiEntityRenderState entityState, PoseStack poseStack,
                                                     SubmitNodeCollector submitNodeCollector, CallbackInfo ci) {
        AvaritiaClient.inventoryRender = true;
    }

    @Inject(method = "renderToTexture", at = @At("RETURN"))
    private void avaritia$endInventoryEntityRender(GuiEntityRenderState entityState, PoseStack poseStack,
                                                   SubmitNodeCollector submitNodeCollector, CallbackInfo ci) {
        AvaritiaClient.inventoryRender = false;
    }
}
