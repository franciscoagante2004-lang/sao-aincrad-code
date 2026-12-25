package com.aincrad.engine.anim;

import com.aincrad.ui.SaoUiFabricMod;
import com.aincrad.ui.item.SaoClassWeapons;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Renders our custom 3D voxel .obj weapon meshes using each weapon's own .mtl map_Kd texture,
 * and during Sword Skills encloses the blade (never the handle/grip) in Forge-style watertight
 * welded-normal SAO cyan-white glowing shells.
 */
public final class SaoObjWeaponRenderer {
    private static final ResourceLocation FALLBACK_TEX =
            ResourceLocation.fromNamespaceAndPath(SaoUiFabricMod.MOD_ID, "textures/item/sao_weapons_palette.png");

    private static final Map<Item, String> ITEM_TO_OBJ = new HashMap<>();
    private static final Map<String, ObjMesh> MESH_CACHE = new ConcurrentHashMap<>();

    static {
        ITEM_TO_OBJ.put(SaoClassWeapons.SAO_ONE_HANDED_SWORD, "sao_elucidator.obj");
        ITEM_TO_OBJ.put(SaoClassWeapons.SAO_DARK_REPULSER, "sao_dark_repulser.obj");
        ITEM_TO_OBJ.put(SaoClassWeapons.SAO_ONE_HANDED_DAGGER, "sao_twin_dagger.obj");
        ITEM_TO_OBJ.put(SaoClassWeapons.SAO_KATANA, "sao_karakurenai.obj");
        ITEM_TO_OBJ.put(SaoClassWeapons.SAO_GREATSWORD, "sao_tyrant_dragon.obj");
        ITEM_TO_OBJ.put(SaoClassWeapons.SAO_GREATAXE, "sao_stout_brand.obj");
        ITEM_TO_OBJ.put(SaoClassWeapons.SAO_SPEAR, "sao_sachi_spear.obj");
        ITEM_TO_OBJ.put(SaoClassWeapons.SAO_SCYTHE, "sao_fatal_scythe.obj");
        ITEM_TO_OBJ.put(SaoClassWeapons.SAO_RAPIER, "sao_lambent_light.obj");
    }

    private SaoObjWeaponRenderer() {}

    public static boolean renderIfSaoWeapon(Item item, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        return renderIfSaoWeapon(item, poseStack, buffer, packedLight, false);
    }

    public static boolean renderIfSaoWeapon(Item item, PoseStack poseStack, MultiBufferSource buffer, int packedLight, boolean skillGlow) {
        String objName = ITEM_TO_OBJ.get(item);
        if (objName == null) return false;
        ObjMesh mesh = MESH_CACHE.computeIfAbsent(objName, SaoObjWeaponRenderer::loadObj);
        if (mesh == null || mesh.quadCount == 0) return false;

        poseStack.pushPose();
        if (objName.contains("dagger")) {
            poseStack.translate(0.0F, 0.12F, 0.0F);
        }
        if (objName.contains("dagger") || objName.equals("sao_stout_brand.obj") || objName.equals("sao_fatal_scythe.obj")) {
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        }
        PoseStack.Pose last = poseStack.last();
        Matrix4f mat = last.pose();
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(mesh.texture));

        for (int i = 0; i < mesh.quadCount; i++) {
            int base = i * 4;
            for (int c = 0; c < 4; c++) {
                int vi = base + c;
                vc.addVertex(mat, mesh.vx[vi], mesh.vy[vi], mesh.vz[vi])
                        .setColor(255, 255, 255, 255)
                        .setUv(mesh.u[vi], mesh.v[vi])
                        .setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(packedLight)
                        .setNormal(last, mesh.nx[vi], mesh.ny[vi], mesh.nz[vi]);
            }
        }

        if (skillGlow && mesh.glowVertCount > 0) {
            VertexConsumer lightningBuf = buffer.getBuffer(RenderType.lightning());
            // Shell 0: Snug bright white-cyan inner coat (0.004F)
            for (int i = 0; i < mesh.glowVertCount; i++) {
                float d = 0.004F * mesh.gtaper[i];
                lightningBuf.addVertex(mat,
                                mesh.gx[i] + mesh.gnx[i] * d,
                                mesh.gy[i] + mesh.gny[i] * d,
                                mesh.gz[i] + mesh.gnz[i] * d)
                        .setColor(205, 248, 255, 235);
            }
            // Shell 1: Snug outer sky-cyan aura wrapping all around the blade (0.016F)
            for (int i = 0; i < mesh.glowVertCount; i++) {
                float d = 0.016F * mesh.gtaper[i];
                lightningBuf.addVertex(mat,
                                mesh.gx[i] + mesh.gnx[i] * d,
                                mesh.gy[i] + mesh.gny[i] * d,
                                mesh.gz[i] + mesh.gnz[i] * d)
                        .setColor(45, 195, 255, 170);
            }
            if (buffer instanceof MultiBufferSource.BufferSource bs) {
                RenderSystem.enablePolygonOffset();
                RenderSystem.polygonOffset(-4.0F, -4.0F);
                GL11.glDepthRange(0.0, 0.9985);
                bs.endBatch(RenderType.lightning());
                GL11.glDepthRange(0.0, 1.0);
                RenderSystem.polygonOffset(0.0F, 0.0F);
                RenderSystem.disablePolygonOffset();
            }
        }

        poseStack.popPose();
        return true;
    }

    private static float getBladeMinY(String objName) {
        if (objName.contains("dagger")) return 0.08F;
        if (objName.contains("stout_brand") || objName.contains("fatal_scythe")) return 0.72F;
        if (objName.contains("sachi_spear")) return 1.05F;
        if (objName.contains("tyrant_dragon")) return 0.20F;
        return 0.12F;
    }

    private static final class PosKey {
        final int x, y, z;

        PosKey(float px, float py, float pz) {
            this.x = Math.round(px * 1200.0F);
            this.y = Math.round(py * 1200.0F);
            this.z = Math.round(pz * 1200.0F);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof PosKey k)) return false;
            return x == k.x && y == k.y && z == k.z;
        }

        @Override
        public int hashCode() {
            int h = x * 73856093;
            h ^= y * 19349663;
            h ^= z * 83492791;
            return h;
        }
    }

    private static final class ObjMesh {
        final ResourceLocation texture;
        final int quadCount;
        final float[] vx, vy, vz, u, v, nx, ny, nz;
        final int glowVertCount;
        final float[] gx, gy, gz, gnx, gny, gnz, gtaper;

        ObjMesh(ResourceLocation texture, int quadCount,
                float[] vx, float[] vy, float[] vz, float[] u, float[] v, float[] nx, float[] ny, float[] nz,
                int glowVertCount, float[] gx, float[] gy, float[] gz, float[] gnx, float[] gny, float[] gnz, float[] gtaper) {
            this.texture = texture;
            this.quadCount = quadCount;
            this.vx = vx; this.vy = vy; this.vz = vz;
            this.u = u; this.v = v;
            this.nx = nx; this.ny = ny; this.nz = nz;
            this.glowVertCount = glowVertCount;
            this.gx = gx; this.gy = gy; this.gz = gz;
            this.gnx = gnx; this.gny = gny; this.gnz = gnz;
            this.gtaper = gtaper;
        }
    }

    private static ResourceLocation resolveMtlTexture(String mtlName) {
        if (mtlName == null || mtlName.isEmpty()) return FALLBACK_TEX;
        String path = "/assets/saoui/models/item/obj/" + mtlName;
        try (InputStream is = SaoObjWeaponRenderer.class.getResourceAsStream(path)) {
            if (is == null) return FALLBACK_TEX;
            BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.startsWith("map_Kd ")) {
                    String ref = line.substring(7).trim();
                    int colon = ref.indexOf(':');
                    String ns = colon >= 0 ? ref.substring(0, colon) : SaoUiFabricMod.MOD_ID;
                    String p = colon >= 0 ? ref.substring(colon + 1) : ref;
                    if (!p.startsWith("textures/")) p = "textures/" + p;
                    if (!p.endsWith(".png")) p = p + ".png";
                    return ResourceLocation.fromNamespaceAndPath(ns, p);
                }
            }
        } catch (Exception ignored) {
        }
        return FALLBACK_TEX;
    }

    private static ObjMesh loadObj(String objName) {
        String path = "/assets/saoui/models/item/obj/" + objName;
        String defaultMtl = objName.replace(".obj", ".mtl");
        ResourceLocation tex = resolveMtlTexture(defaultMtl);
        try (InputStream is = SaoObjWeaponRenderer.class.getResourceAsStream(path)) {
            if (is == null) {
                return new ObjMesh(tex, 0, new float[0], new float[0], new float[0], new float[0], new float[0],
                        new float[0], new float[0], new float[0], 0, new float[0], new float[0], new float[0],
                        new float[0], new float[0], new float[0], new float[0]);
            }
            List<float[]> posList = new ArrayList<>();
            List<float[]> uvList = new ArrayList<>();
            List<float[]> nrmList = new ArrayList<>();
            List<int[][]> quads = new ArrayList<>();

            BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.startsWith("mtllib ")) {
                    tex = resolveMtlTexture(line.substring(7).trim());
                } else if (line.startsWith("v ")) {
                    String[] p = line.split("\\s+");
                    posList.add(new float[]{Float.parseFloat(p[1]), Float.parseFloat(p[2]), Float.parseFloat(p[3])});
                } else if (line.startsWith("vt ")) {
                    String[] p = line.split("\\s+");
                    uvList.add(new float[]{Float.parseFloat(p[1]), 1.0F - Float.parseFloat(p[2])});
                } else if (line.startsWith("vn ")) {
                    String[] p = line.split("\\s+");
                    nrmList.add(new float[]{Float.parseFloat(p[1]), Float.parseFloat(p[2]), Float.parseFloat(p[3])});
                } else if (line.startsWith("f ")) {
                    String[] p = line.split("\\s+");
                    int verts = p.length - 1;
                    if (verts < 3) continue;
                    int[][] q = new int[4][3];
                    for (int i = 0; i < 4; i++) {
                        String tok = p[1 + Math.min(i, verts - 1)];
                        String[] idx = tok.split("/");
                        q[i][0] = Integer.parseInt(idx[0]) - 1;
                        q[i][1] = (idx.length > 1 && !idx[1].isEmpty()) ? Integer.parseInt(idx[1]) - 1 : 0;
                        q[i][2] = (idx.length > 2 && !idx[2].isEmpty()) ? Integer.parseInt(idx[2]) - 1 : 0;
                    }
                    quads.add(q);
                }
            }

            int qc = quads.size();
            float[] vx = new float[qc * 4], vy = new float[qc * 4], vz = new float[qc * 4];
            float[] u = new float[qc * 4], v = new float[qc * 4];
            float[] nx = new float[qc * 4], ny = new float[qc * 4], nz = new float[qc * 4];

            float bladeMinY = getBladeMinY(objName);
            List<Integer> bladeQuads = new ArrayList<>();
            Map<PosKey, float[]> normalAccum = new HashMap<>(1024);

            for (int qi = 0; qi < qc; qi++) {
                int[][] q = quads.get(qi);
                boolean anyInBlade = false;
                for (int c = 0; c < 4; c++) {
                    int outIdx = qi * 4 + c;
                    float[] vp = posList.get(Math.max(0, Math.min(posList.size() - 1, q[c][0])));
                    float[] vt = uvList.isEmpty() ? new float[]{0, 0} : uvList.get(Math.max(0, Math.min(uvList.size() - 1, q[c][1])));
                    float[] vn = nrmList.isEmpty() ? new float[]{0, 1, 0} : nrmList.get(Math.max(0, Math.min(nrmList.size() - 1, q[c][2])));
                    vx[outIdx] = vp[0]; vy[outIdx] = vp[1]; vz[outIdx] = vp[2];
                    u[outIdx] = vt[0]; v[outIdx] = vt[1];
                    nx[outIdx] = vn[0]; ny[outIdx] = vn[1]; nz[outIdx] = vn[2];
                    if (vp[1] >= bladeMinY) {
                        anyInBlade = true;
                    }
                }
                if (anyInBlade) {
                    bladeQuads.add(qi);
                    int b = qi * 4;
                    float e1x = vx[b + 1] - vx[b], e1y = vy[b + 1] - vy[b], e1z = vz[b + 1] - vz[b];
                    float e2x = vx[b + 2] - vx[b], e2y = vy[b + 2] - vy[b], e2z = vz[b + 2] - vz[b];
                    float fnx = e1y * e2z - e1z * e2y;
                    float fny = e1z * e2x - e1x * e2z;
                    float fnz = e1x * e2y - e1y * e2x;
                    float flen = (float) Math.sqrt(fnx * fnx + fny * fny + fnz * fnz);
                    if (flen > 1.0E-6F) {
                        fnx /= flen; fny /= flen; fnz /= flen;
                    } else {
                        fnx = 0.0F; fny = 1.0F; fnz = 0.0F;
                    }
                    for (int c = 0; c < 4; c++) {
                        int vi = b + c;
                        PosKey key = new PosKey(vx[vi], vy[vi], vz[vi]);
                        float vnx = nx[vi], vny = ny[vi], vnz = nz[vi];
                        if (vnx * vnx + vny * vny + vnz * vnz < 1.0E-4F) {
                            vnx = fnx; vny = fny; vnz = fnz;
                        }
                        float[] acc = normalAccum.computeIfAbsent(key, k -> new float[]{0.0F, 0.0F, 0.0F, vx[vi], vy[vi], vz[vi]});
                        acc[0] += vnx;
                        acc[1] += vny;
                        acc[2] += vnz;
                    }
                }
            }

            float midX = 0.0F, midY = 0.0F, midZ = 0.0F;
            for (float[] acc : normalAccum.values()) {
                midX += acc[3]; midY += acc[4]; midZ += acc[5];
            }
            if (!normalAccum.isEmpty()) {
                midX /= normalAccum.size();
                midY /= normalAccum.size();
                midZ /= normalAccum.size();
            }
            for (float[] acc : normalAccum.values()) {
                float len = (float) Math.sqrt(acc[0] * acc[0] + acc[1] * acc[1] + acc[2] * acc[2]);
                if (len > 0.15F) {
                    acc[0] /= len; acc[1] /= len; acc[2] /= len;
                } else {
                    float rx = acc[3] - midX, ry = acc[4] - midY, rz = acc[5] - midZ;
                    float rlen = (float) Math.sqrt(rx * rx + ry * ry + rz * rz);
                    if (rlen > 1.0E-5F) {
                        acc[0] = rx / rlen; acc[1] = ry / rlen; acc[2] = rz / rlen;
                    } else {
                        acc[0] = 0.0F; acc[1] = 1.0F; acc[2] = 0.0F;
                    }
                }
            }

            int glowVertCount = bladeQuads.size() * 4;
            float[] gx = new float[glowVertCount], gy = new float[glowVertCount], gz = new float[glowVertCount];
            float[] gnx = new float[glowVertCount], gny = new float[glowVertCount], gnz = new float[glowVertCount];
            float[] gtaper = new float[glowVertCount];
            int gi = 0;
            for (int qi : bladeQuads) {
                int b = qi * 4;
                for (int c = 0; c < 4; c++) {
                    int vi = b + c;
                    PosKey key = new PosKey(vx[vi], vy[vi], vz[vi]);
                    float[] wn = normalAccum.get(key);
                    gx[gi] = vx[vi]; gy[gi] = vy[vi]; gz[gi] = vz[vi];
                    gnx[gi] = wn[0]; gny[gi] = wn[1]; gnz[gi] = wn[2];
                    gtaper[gi] = Math.max(0.0F, Math.min(1.0F, (vy[vi] - bladeMinY) / 0.06F));
                    gi++;
                }
            }

            return new ObjMesh(tex, qc, vx, vy, vz, u, v, nx, ny, nz,
                    glowVertCount, gx, gy, gz, gnx, gny, gnz, gtaper);
        } catch (Exception e) {
            return new ObjMesh(tex, 0, new float[0], new float[0], new float[0], new float[0], new float[0],
                    new float[0], new float[0], new float[0], 0, new float[0], new float[0], new float[0],
                    new float[0], new float[0], new float[0], new float[0]);
        }
    }
}
