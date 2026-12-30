package com.misterblusky9.suityourself.compat.simulated.live.client;

import dev.simulated_team.simulated.Simulated;
import foundry.veil.api.client.render.shader.processor.ShaderPreProcessor;
import io.github.ocelot.glslprocessor.api.GlslParser;
import io.github.ocelot.glslprocessor.api.GlslSyntaxException;
import io.github.ocelot.glslprocessor.api.node.GlslTree;
import net.minecraft.resources.ResourceLocation;

final class SquareDiagramShader implements ShaderPreProcessor {
    private static final ResourceLocation SHADER = Simulated.path("contraption_diagram/outline_diagram");
    private static final String WHOLE_SQUARE = """
            float suityourself_scene(vec2 pos, vec2 size) {
                if (size.x == size.y && size.x > 90.0) return sdBox(pos - size * 0.5, size * 0.5 - 8.0);
                return 0.0;
            }
            """;

    @Override
    public void modify(Context context, GlslTree tree) throws GlslSyntaxException {
        if (!context.isFragment() || !SHADER.equals(context.name())) return;
        var skipButtons = GlslParser.parse(WHOLE_SQUARE).functions().findFirst().orElseThrow().getBody().get(0);
        tree.functions().filter(function -> function.getName().equals("sdScene")).findFirst()
                .ifPresent(function -> function.getBody().add(0, skipButtons));
    }
}
