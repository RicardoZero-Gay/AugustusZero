/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.model.ModelBox
 *  net.minecraft.client.model.ModelRenderer
 *  net.minecraft.client.model.PositionTextureVertex
 *  net.minecraft.client.model.TexturedQuad
 *  net.minecraft.util.Vec3
 *  org.lwjgl.opengl.GL11
 */
package xyz.daikirai.render.weaponmodel;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.model.PositionTextureVertex;
import net.minecraft.client.model.TexturedQuad;
import net.minecraft.util.Vec3;
import org.lwjgl.opengl.GL11;

final class PlayerLimbSlicer {
    private static final Map<ModelRenderer, Optional<SegmentedLimb>> CACHE = new WeakHashMap<ModelRenderer, Optional<SegmentedLimb>>();

    private PlayerLimbSlicer() {
    }

    public static SegmentedLimb getSegmented(ModelRenderer part, boolean arm) {
        if (part == null) {
            return null;
        }
        return CACHE.computeIfAbsent(part, key -> Optional.ofNullable(PlayerLimbSlicer.slicePart(key, arm))).orElse(null);
    }

    private static SegmentedLimb slicePart(ModelRenderer part, boolean arm) {
        ArrayList<Polygon> rawPolys = new ArrayList<Polygon>();
        for (Object cube : part.cubeList) {
            ModelBox box = (ModelBox)cube;
            for (TexturedQuad quad : box.getQuadList()) {
                PositionTextureVertex[] vertices = quad.vertexPositions;
                ArrayList<Vertex> list = new ArrayList<Vertex>(vertices.length);
                for (PositionTextureVertex vertex : vertices) {
                    Vec3 position = vertex.vector3D;
                    list.add(new Vertex((float)position.xCoord / 16.0f, (float)position.yCoord / 16.0f, (float)position.zCoord / 16.0f, vertex.texturePositionX, vertex.texturePositionY));
                }
                Vec3 edge1 = vertices[1].vector3D.subtract(vertices[0].vector3D);
                Vec3 edge2 = vertices[2].vector3D.subtract(vertices[0].vector3D);
                Vec3 normal = edge1.crossProduct(edge2).normalize();
                rawPolys.add(new Polygon(list, (float)normal.xCoord, (float)normal.yCoord, (float)normal.zCoord));
            }
        }
        if (rawPolys.isEmpty()) {
            return null;
        }
        float minX = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        for (Polygon poly : rawPolys) {
            for (Vertex v : poly.vertices) {
                if (v.x < minX) {
                    minX = v.x;
                }
                if (!(v.x > maxX)) continue;
                maxX = v.x;
            }
        }
        float centerX = (minX + maxX) * 0.5f;
        float topY = arm ? -0.125f : 0.0f;
        float splitY = arm ? 0.25f : 0.375f;
        ArrayList<Polygon> upperPolys = new ArrayList<Polygon>();
        ArrayList<Polygon> lowerPolys = new ArrayList<Polygon>();
        for (Polygon poly : rawPolys) {
            List<Vertex> lowerClipped;
            ArrayList<Vertex> centered = new ArrayList<Vertex>(poly.vertices.size());
            for (Vertex v : poly.vertices) {
                centered.add(new Vertex(v.x - centerX, v.y, v.z, v.u, v.v));
            }
            List<Vertex> upperClipped = PlayerLimbSlicer.clipByY(centered, splitY, true);
            if (upperClipped.size() >= 3) {
                upperPolys.add(new Polygon(PlayerLimbSlicer.shiftY(upperClipped, -topY), poly.nx, poly.ny, poly.nz));
            }
            if ((lowerClipped = PlayerLimbSlicer.clipByY(centered, splitY, false)).size() < 3) continue;
            lowerPolys.add(new Polygon(PlayerLimbSlicer.shiftY(lowerClipped, -splitY), poly.nx, poly.ny, poly.nz));
        }
        if (upperPolys.isEmpty() || lowerPolys.isEmpty()) {
            return null;
        }
        return new SegmentedLimb(upperPolys, lowerPolys);
    }

    private static List<Vertex> shiftY(List<Vertex> verts, float dy) {
        ArrayList<Vertex> out = new ArrayList<Vertex>(verts.size());
        for (Vertex v : verts) {
            out.add(new Vertex(v.x, v.y + dy, v.z, v.u, v.v));
        }
        return out;
    }

    private static List<Vertex> clipByY(List<Vertex> input, float splitY, boolean keepLess) {
        ArrayList<Vertex> out = new ArrayList<Vertex>(input.size() + 2);
        int n = input.size();
        if (n == 0) {
            return out;
        }
        Vertex prev = input.get(n - 1);
        boolean prevIn = keepLess ? prev.y <= splitY + 1.0E-5f : prev.y >= splitY - 1.0E-5f;
        for (int i = 0; i < n; ++i) {
            Vertex curr = input.get(i);
            boolean currIn = keepLess ? curr.y <= splitY + 1.0E-5f : curr.y >= splitY - 1.0E-5f;
            if (currIn) {
                if (!prevIn) {
                    out.add(PlayerLimbSlicer.intersectY(prev, curr, splitY));
                }
                out.add(curr);
            } else if (prevIn) {
                out.add(PlayerLimbSlicer.intersectY(prev, curr, splitY));
            }
            prev = curr;
            prevIn = currIn;
        }
        return out;
    }

    private static Vertex intersectY(Vertex a, Vertex b, float splitY) {
        float dy = b.y - a.y;
        float t = Math.abs(dy) < 1.0E-6f ? 0.5f : (splitY - a.y) / dy;
        t = Math.max(0.0f, Math.min(1.0f, t));
        return new Vertex(a.x + (b.x - a.x) * t, splitY, a.z + (b.z - a.z) * t, a.u + (b.u - a.u) * t, a.v + (b.v - a.v) * t);
    }

    static final class SegmentedLimb {
        private final List<Polygon> upper;
        private final List<Polygon> lower;

        SegmentedLimb(List<Polygon> upper, List<Polygon> lower) {
            this.upper = upper;
            this.lower = lower;
        }

        void draw(boolean lowerHalf) {
            GL11.glBegin((int)4);
            for (Polygon polygon : lowerHalf ? this.lower : this.upper) {
                GL11.glNormal3f((float)polygon.nx, (float)polygon.ny, (float)polygon.nz);
                int i = 1;
                while (i + 1 < polygon.vertices.size()) {
                    SegmentedLimb.vertex(polygon.vertices.get(0));
                    SegmentedLimb.vertex(polygon.vertices.get(i));
                    SegmentedLimb.vertex(polygon.vertices.get(i + 1));
                    ++i;
                }
            }
            GL11.glEnd();
        }

        private static void vertex(Vertex vertex) {
            GL11.glTexCoord2f((float)vertex.u, (float)vertex.v);
            GL11.glVertex3f((float)vertex.x, (float)vertex.y, (float)vertex.z);
        }
    }

    private static final class Polygon {
        final List<Vertex> vertices;
        final float nx;
        final float ny;
        final float nz;

        Polygon(List<Vertex> vertices, float nx, float ny, float nz) {
            this.vertices = vertices;
            this.nx = nx;
            this.ny = ny;
            this.nz = nz;
        }
    }

    private static final class Vertex {
        final float x;
        final float y;
        final float z;
        final float u;
        final float v;

        Vertex(float x, float y, float z, float u, float v) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.u = u;
            this.v = v;
        }
    }
}

