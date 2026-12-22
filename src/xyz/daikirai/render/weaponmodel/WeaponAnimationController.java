/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.joml.Quaternionf
 */
package xyz.daikirai.render.weaponmodel;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.joml.Quaternionf;
import xyz.daikirai.render.weaponmodel.BlockDeltaAssetManager;
import xyz.daikirai.render.weaponmodel.WeaponAnimationSet;
import xyz.daikirai.render.weaponmodel.WeaponSoundEngine;

public final class WeaponAnimationController {
    private static final float BLEND_SECONDS = 0.14f;
    private String currentWeaponId = "";
    private boolean wasHoldingWeapon;
    private String currentClip = "idle";
    private double clipStartSec;
    private String prevClip;
    private double prevClipElapsedSec;
    private double blendStartSec;
    private int comboStep;
    private double lastAttackSec = Double.NEGATIVE_INFINITY;
    private double lastSoundCursorSec = -1.0;
    private String lastSoundClip = "";
    private final WeaponAnimationSet.HandPose currHandPose = new WeaponAnimationSet.HandPose();
    private final WeaponAnimationSet.HandPose prevHandPose = new WeaponAnimationSet.HandPose();
    private final WeaponAnimationSet.HandPose blendedHandPose = new WeaponAnimationSet.HandPose();
    private boolean preferSheathedForm;

    public void reset() {
        this.currentClip = "idle";
        this.prevClip = null;
        this.comboStep = 0;
        this.wasHoldingWeapon = false;
        this.lastAttackSec = Double.NEGATIVE_INFINITY;
        this.lastSoundCursorSec = -1.0;
        this.lastSoundClip = "";
        WeaponSoundEngine.getInstance().stopAll();
    }

    public void updateHeldWeapon(String weaponId, BlockDeltaAssetManager.LoadedWeapon weapon) {
        boolean weaponChanged;
        boolean holding = weapon != null;
        double now = WeaponAnimationController.nowSec();
        boolean bl = weaponChanged = !weaponId.equals(this.currentWeaponId);
        if (weaponChanged) {
            this.currentWeaponId = weaponId;
            this.currentClip = "idle";
            this.prevClip = null;
            this.clipStartSec = now;
            this.comboStep = 0;
            this.lastSoundCursorSec = -1.0;
            this.lastSoundClip = "";
            WeaponSoundEngine.getInstance().stopAll();
        }
        if (holding && (!this.wasHoldingWeapon || weaponChanged)) {
            this.triggerEquip(weapon, now);
        } else if (!holding && this.wasHoldingWeapon) {
            this.comboStep = 0;
            this.currentClip = "idle";
            this.prevClip = null;
            this.lastSoundCursorSec = -1.0;
            this.lastSoundClip = "";
            WeaponSoundEngine.getInstance().stopSequenceSounds();
        }
        this.wasHoldingWeapon = holding;
    }

    public void tickSounds(BlockDeltaAssetManager.LoadedWeapon weapon, boolean playSounds, float volume, float speed) {
        List<WeaponAnimationSet.SoundMarker> markers;
        if (!playSounds || volume <= 0.001f || weapon == null || weapon.metadata == null || !this.wasHoldingWeapon) {
            return;
        }
        String clip = this.currentClip;
        double elapsed = Math.max(0.0, (WeaponAnimationController.nowSec() - this.clipStartSec) * (double)speed);
        if (!clip.equals(this.lastSoundClip)) {
            this.lastSoundClip = clip;
            this.lastSoundCursorSec = -0.001;
        }
        if ((markers = weapon.metadata.clipSoundMarkers.get(clip)) != null && !markers.isEmpty()) {
            for (WeaponAnimationSet.SoundMarker marker : markers) {
                if (!((double)marker.startSec > this.lastSoundCursorSec) || !((double)marker.startSec <= elapsed)) continue;
                WeaponSoundEngine.getInstance().playEvent(weapon.id, marker.eventId, weapon.metadata, volume, marker.stopOnExit);
            }
        }
        this.lastSoundCursorSec = elapsed;
    }

    public void setPreferSheathedForm(boolean preferSheathed) {
        this.preferSheathedForm = preferSheathed;
    }

    private String resolveFormClip(BlockDeltaAssetManager.LoadedWeapon weapon, String baseName) {
        String sheathed;
        if (this.preferSheathedForm && weapon != null && weapon.handTracks != null && weapon.metadata != null && "sheathed".equalsIgnoreCase(weapon.metadata.defaultForm) && weapon.handTracks.getClip(sheathed = "sheathed_" + baseName) != null) {
            return sheathed;
        }
        return baseName;
    }

    public void triggerAttack(BlockDeltaAssetManager.LoadedWeapon weapon, int maxAttacksPerSecond) {
        if (weapon == null || !this.wasHoldingWeapon) {
            return;
        }
        double now = WeaponAnimationController.nowSec();
        if (now - this.lastAttackSec < 1.0 / (double)maxAttacksPerSecond) {
            return;
        }
        if (now - this.lastAttackSec > 1.35) {
            this.comboStep = 0;
        }
        this.comboStep = this.comboStep % 3 + 1;
        String candidate = this.resolveFormClip(weapon, "attack" + this.comboStep);
        if (weapon.handTracks != null && weapon.handTracks.getClip(candidate) == null) {
            candidate = this.resolveFormClip(weapon, "attack1");
            if (weapon.handTracks.getClip(candidate) == null) {
                candidate = "attack1";
            }
            this.comboStep = 1;
        }
        this.lastAttackSec = now;
        this.transitionTo(candidate, now);
    }

    public void triggerInspect(BlockDeltaAssetManager.LoadedWeapon weapon) {
        if (weapon == null || !this.wasHoldingWeapon) {
            return;
        }
        if (this.currentClip.contains("attack") || this.currentClip.contains("equip")) {
            return;
        }
        String clip = this.resolveFormClip(weapon, "inspect");
        if (weapon.handTracks != null && weapon.handTracks.getClip(clip) != null) {
            this.transitionTo(clip, WeaponAnimationController.nowSec());
        } else if (weapon.handTracks != null && weapon.handTracks.getClip("inspect") != null) {
            this.transitionTo("inspect", WeaponAnimationController.nowSec());
        }
    }

    private void triggerEquip(BlockDeltaAssetManager.LoadedWeapon weapon, double now) {
        this.comboStep = 0;
        WeaponSoundEngine.getInstance().stopSequenceSounds();
        String clip = this.resolveFormClip(weapon, "equip");
        String specialClip = this.resolveFormClip(weapon, "equip_special");
        if (weapon != null && weapon.handTracks != null && weapon.handTracks.getClip(specialClip) != null) {
            float prob;
            float f = prob = weapon.metadata != null ? weapon.metadata.specialEquipProbability : 0.3f;
            if (ThreadLocalRandom.current().nextFloat() < prob) {
                clip = specialClip;
            }
        }
        if (weapon != null && weapon.handTracks != null && weapon.handTracks.getClip(clip) == null && weapon.handTracks.getClip(clip = this.resolveFormClip(weapon, "idle")) == null) {
            clip = "idle";
        }
        this.prevClip = null;
        this.currentClip = clip;
        this.clipStartSec = now;
        this.blendStartSec = now;
        this.lastSoundClip = "";
        this.lastSoundCursorSec = -0.001;
    }

    private void transitionTo(String nextClip, double now) {
        WeaponSoundEngine.getInstance().stopSequenceSounds();
        this.prevClip = this.currentClip;
        this.prevClipElapsedSec = now - this.clipStartSec;
        this.currentClip = nextClip;
        this.clipStartSec = now;
        this.blendStartSec = now;
        this.lastSoundClip = "";
        this.lastSoundCursorSec = -0.001;
    }

    public void advance(BlockDeltaAssetManager.LoadedWeapon weapon, float speed) {
        if (weapon == null || weapon.handTracks == null || this.currentClip.endsWith("idle")) {
            return;
        }
        WeaponAnimationSet.HandClip clip = weapon.handTracks.getClip(this.currentClip);
        if (clip == null || this.getCurrentElapsedSeconds() * (double)speed >= (double)clip.duration) {
            this.transitionTo(this.resolveFormClip(weapon, "idle"), WeaponAnimationController.nowSec());
        }
    }

    public String getCurrentClip() {
        return this.currentClip;
    }

    public double getCurrentElapsedSeconds() {
        return Math.max(0.0, WeaponAnimationController.nowSec() - this.clipStartSec);
    }

    public WeaponAnimationSet.HandPose evaluateFirstPerson(BlockDeltaAssetManager.LoadedWeapon weapon, float speed) {
        WeaponAnimationSet.HandPose resultHand;
        float blendAlpha;
        boolean isLoop;
        WeaponAnimationSet.HandClip activeHand;
        if (weapon == null || weapon.handTracks == null) {
            return null;
        }
        double now = WeaponAnimationController.nowSec();
        double elapsed = (now - this.clipStartSec) * (double)speed;
        String idleClip = this.resolveFormClip(weapon, "idle");
        if (weapon.handTracks.getClip(idleClip) == null) {
            idleClip = "idle";
        }
        if ((activeHand = weapon.handTracks.getClip(this.currentClip)) == null) {
            activeHand = weapon.handTracks.getClip(idleClip);
            this.currentClip = idleClip;
        }
        boolean bl = isLoop = "idle".equals(this.currentClip) || "sheathed_idle".equals(this.currentClip);
        if (!isLoop && activeHand != null && elapsed >= (double)activeHand.duration) {
            this.transitionTo(idleClip, now);
            elapsed = 0.0;
            activeHand = weapon.handTracks.getClip(idleClip);
            isLoop = true;
        }
        weapon.handTracks.sample(activeHand, elapsed, isLoop, this.currHandPose);
        float f = blendAlpha = this.prevClip != null ? (float)Math.min(1.0, (now - this.blendStartSec) / (double)0.14f) : 1.0f;
        if (blendAlpha < 0.999f && this.prevClip != null) {
            WeaponAnimationSet.HandClip prevHand = weapon.handTracks.getClip(this.prevClip);
            if (prevHand != null) {
                weapon.handTracks.sample(prevHand, (this.prevClipElapsedSec + (now - this.blendStartSec)) * (double)speed, "idle".equals(this.prevClip), this.prevHandPose);
                WeaponAnimationSet.HandTrackSet.blend(this.prevHandPose, this.currHandPose, blendAlpha, this.blendedHandPose);
                resultHand = this.blendedHandPose;
            } else {
                resultHand = this.currHandPose;
            }
        } else {
            this.prevClip = null;
            resultHand = this.currHandPose;
        }
        if (weapon.firstPersonModel != null) {
            WeaponAnimationSet.BoneClip boneClip = null;
            if (weapon.firstPersonAnims != null && (boneClip = weapon.firstPersonAnims.getClip(this.currentClip)) == null) {
                boneClip = weapon.firstPersonAnims.getClip("idle");
            }
            if (boneClip != null && weapon.firstPersonAnims.boneCount == weapon.firstPersonModel.bones.length) {
                boolean boneLoop = "idle".equals(boneClip.name) || "sheathed_idle".equals(boneClip.name);
                weapon.firstPersonAnims.sample(boneClip, elapsed, boneLoop, weapon.fpBoneTrsScratch);
                weapon.firstPersonModel.skin(weapon.fpBoneTrsScratch);
            } else {
                weapon.firstPersonModel.skin(null);
            }
        }
        return resultHand;
    }

    public Quaternionf sampleCameraRotation(BlockDeltaAssetManager.LoadedWeapon weapon, float speed) {
        if (weapon == null || weapon.cameraTracks == null || !this.wasHoldingWeapon) {
            return null;
        }
        if ("idle".equals(this.currentClip)) {
            return null;
        }
        if (!weapon.cameraTracks.clips.containsKey(this.currentClip)) {
            return null;
        }
        double elapsed = (WeaponAnimationController.nowSec() - this.clipStartSec) * (double)speed;
        return weapon.cameraTracks.sampleRotation(this.currentClip, elapsed, false);
    }

    private static double nowSec() {
        return (double)System.nanoTime() / 1.0E9;
    }
}

