package com.discnet.noise;

import android.content.Context;
import android.graphics.Rect;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import static android.opengl.GLES20.*;

/** A preview-only optical pass. The export renderer never constructs this material. */
final class PreviewGlass {
    private final int program, position, extent, density, image;
    private final int[] texture = new int[1];
    private final FloatBuffer quad = ByteBuffer.allocateDirect(32)
        .order(ByteOrder.nativeOrder()).asFloatBuffer();
    private int allocatedWidth, allocatedHeight;
    private static final String VERTEX =
        "attribute vec2 aPoint; varying vec2 uv; void main(){uv=.5+.5*aPoint;gl_Position=vec4(aPoint,0.,1.);}";

    PreviewGlass(Context context) throws IOException {
        program = GlPipeline.link(VERTEX, GlPipeline.read(context, "preview-glass.frag"));
        position = glGetAttribLocation(program, "aPoint");
        extent = glGetUniformLocation(program, "size");
        density = glGetUniformLocation(program, "density");
        image = glGetUniformLocation(program, "scene");
        quad.put(new float[]{-1,-1,1,-1,-1,1,1,1}).position(0);
        glGenTextures(1, texture, 0);
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, texture[0]);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
    }

    void draw(Rect tray, int width, int height, float scale) {
        if (tray.isEmpty() || tray.left < 0 || tray.top < 0 ||
                tray.right > width || tray.bottom > height) return;
        int w = tray.width(), h = tray.height(), y = height - tray.bottom;
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, texture[0]);
        if (w != allocatedWidth || h != allocatedHeight) {
            glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, null);
            allocatedWidth = w;
            allocatedHeight = h;
        }
        // Sample the small rectangle AFTER grading, cropping, zoom and comparison.
        glCopyTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, tray.left, y, w, h);
        glViewport(tray.left, y, w, h);
        glUseProgram(program);
        glUniform1i(image, 0);
        glUniform2f(extent, w, h);
        glUniform1f(density, scale);
        glVertexAttribPointer(position, 2, GL_FLOAT, false, 0, quad);
        glEnableVertexAttribArray(position);
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
        glDisableVertexAttribArray(position);
        glViewport(0, 0, width, height);
    }
}
