package committee.nova.mods.avaritia.mixin.client;

import com.mojang.blaze3d.IndexType;
import com.mojang.blaze3d.buffers.GpuBuffer;
import committee.nova.mods.avaritia.client.shader.AvaritiaShaderUniforms;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PreparedRenderType.class)
public abstract class PreparedRenderTypeMixin {
    @Inject(
            method = "drawFromBuffer(Lcom/mojang/blaze3d/buffers/GpuBuffer;Lcom/mojang/blaze3d/buffers/GpuBuffer;Lcom/mojang/blaze3d/IndexType;III)V",
            at = @At("HEAD")
    )
    private void avaritia$beforeDrawFromBuffer(GpuBuffer vertexBuffer, GpuBuffer indexBuffer, IndexType indexType,
                                               int baseVertex, int firstIndex, int indexCount, CallbackInfo ci) {
        AvaritiaShaderUniforms.setActivePrepared((PreparedRenderType) (Object) this);
    }

    @Inject(
            method = "drawFromBuffer(Lcom/mojang/blaze3d/buffers/GpuBuffer;Lcom/mojang/blaze3d/buffers/GpuBuffer;Lcom/mojang/blaze3d/IndexType;III)V",
            at = @At("RETURN")
    )
    private void avaritia$afterDrawFromBuffer(GpuBuffer vertexBuffer, GpuBuffer indexBuffer, IndexType indexType,
                                              int baseVertex, int firstIndex, int indexCount, CallbackInfo ci) {
        AvaritiaShaderUniforms.clearActivePrepared((PreparedRenderType) (Object) this);
    }
}
