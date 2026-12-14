package committee.nova.mods.avaritia.mixin.client;

import committee.nova.mods.avaritia.client.shader.AvaritiaShaderUniforms;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RenderType.class)
public abstract class RenderTypeMixin {
    @Inject(method = "prepare", at = @At("RETURN"))
    private void avaritia$registerPreparedRenderType(CallbackInfoReturnable<PreparedRenderType> cir) {
        AvaritiaShaderUniforms.registerPrepared(cir.getReturnValue(), (RenderType) (Object) this);
    }
}
