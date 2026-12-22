/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.joml.Matrix4f
 *  org.joml.Quaternionf
 *  org.joml.Vector3f
 */
package xyz.daikirai.render.weaponmodel;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class PlayerMotionPose {
    public final PartTransform head;
    public final PartTransform body;
    public final PartTransform rightArmFallback;
    public final PartTransform leftArmFallback;
    public final PartTransform rightLegFallback;
    public final PartTransform leftLegFallback;
    public final Matrix4f rightUpperArm;
    public final Matrix4f rightForearm;
    public final Matrix4f leftUpperArm;
    public final Matrix4f leftForearm;
    public final Matrix4f rightThigh;
    public final Matrix4f rightShin;
    public final Matrix4f leftThigh;
    public final Matrix4f leftShin;
    public final Matrix4f weaponAttachMatrix;
    public final boolean overrideArms;
    public final boolean hasCustomWeapon;
    public final String weaponId;
    public final String weaponClip;
    public final double weaponClipTime;
    public final boolean weaponHasGlint;

    public PlayerMotionPose(PartTransform head, PartTransform body, PartTransform rightArmFallback, PartTransform leftArmFallback, PartTransform rightLegFallback, PartTransform leftLegFallback, Matrix4f rightUpperArm, Matrix4f rightForearm, Matrix4f leftUpperArm, Matrix4f leftForearm, Matrix4f rightThigh, Matrix4f rightShin, Matrix4f leftThigh, Matrix4f leftShin, Matrix4f weaponAttachMatrix, boolean overrideArms, boolean hasCustomWeapon, String weaponId, String weaponClip, double weaponClipTime, boolean weaponHasGlint) {
        this.head = head;
        this.body = body;
        this.rightArmFallback = rightArmFallback;
        this.leftArmFallback = leftArmFallback;
        this.rightLegFallback = rightLegFallback;
        this.leftLegFallback = leftLegFallback;
        this.rightUpperArm = rightUpperArm;
        this.rightForearm = rightForearm;
        this.leftUpperArm = leftUpperArm;
        this.leftForearm = leftForearm;
        this.rightThigh = rightThigh;
        this.rightShin = rightShin;
        this.leftThigh = leftThigh;
        this.leftShin = leftShin;
        this.weaponAttachMatrix = weaponAttachMatrix;
        this.overrideArms = overrideArms;
        this.hasCustomWeapon = hasCustomWeapon;
        this.weaponId = weaponId;
        this.weaponClip = weaponClip;
        this.weaponClipTime = weaponClipTime;
        this.weaponHasGlint = weaponHasGlint;
    }

    public static final class PartTransform {
        public final Vector3f originPx;
        public final Quaternionf rotation;
        public final Vector3f scale;

        public PartTransform(Vector3f originPx, Quaternionf rotation, Vector3f scale) {
            this.originPx = originPx;
            this.rotation = rotation;
            this.scale = scale;
        }
    }
}

