/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.augustus.events.EventAttackEntity
 *  net.augustus.events.listeners.AttackEntityListener
 *  net.augustus.events.listeners.TickListener
 *  net.augustus.modules.Categorys
 *  net.augustus.modules.Module
 *  net.augustus.settings.BooleanValue
 *  net.augustus.settings.DoubleValue
 *  net.augustus.settings.StringValue
 *  net.minecraft.client.entity.AbstractClientPlayer
 *  net.minecraft.client.entity.EntityPlayerSP
 *  net.minecraft.client.model.ModelBiped
 *  net.minecraft.client.model.ModelPlayer
 *  net.minecraft.client.renderer.GlStateManager
 *  net.minecraft.entity.Entity
 *  net.minecraft.item.ItemAxe
 *  net.minecraft.item.ItemStack
 *  net.minecraft.item.ItemSword
 *  org.lwjgl.input.Keyboard
 */
package net.augustus.modules.render;

import java.awt.Color;
import net.augustus.events.EventAttackEntity;
import net.augustus.events.listeners.AttackEntityListener;
import net.augustus.events.listeners.TickListener;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.DoubleValue;
import net.augustus.settings.StringValue;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import org.lwjgl.input.Keyboard;
import xyz.daikirai.render.weaponmodel.BlockDeltaAssetManager;
import xyz.daikirai.render.weaponmodel.BlockDeltaPaths;
import xyz.daikirai.render.weaponmodel.FirstPersonWeaponRenderer;
import xyz.daikirai.render.weaponmodel.PlayerMotionController;
import xyz.daikirai.render.weaponmodel.PlayerMotionPose;
import xyz.daikirai.render.weaponmodel.ThirdPersonWeaponRenderer;
import xyz.daikirai.render.weaponmodel.WeaponAnimationController;
import xyz.daikirai.render.weaponmodel.WeaponAnimationSet;

public class WeaponModel
extends Module
implements TickListener,
AttackEntityListener {
    private static final int[] INSPECT_KEYS = new int[]{21, 19, 33, 34, 35, 47, 45, 44, 0};
    public final StringValue weapon = new StringValue((Module)this, "Weapon", "w01 \u91cd\u5851", new String[]{"w01 \u91cd\u5851", "w02 \u4fe1\u6761", "w03 \u5317\u6781\u661f", "w04 \u5760\u661f\u8005", "w05 \u6697\u661f", "w06 \u9ed1\u4f24", "w07 \u9f99\u7259", "w08 \u601c\u60af", "w09 \u9ed1\u6d77", "w10 \u8d64\u67ad", "w11 \u5f71\u950b", "w12 \u9ed1\u9e70", "w13 \u6218\u672f\u5315\u9996", "w14 \u633d\u6b4c", "w15 \u7535\u952f\u60ca\u9b42", "w16 \u5904\u5211\u80051\u9636", "w17 \u5904\u5211\u80052\u9636", "w18 \u5904\u5211\u80053\u9636", "w19 \u5904\u5211\u80054\u9636"});
    public final BooleanValue firstPerson = new BooleanValue((Module)this, "First-person weapon", true);
    public final BooleanValue thirdPersonWeapon = new BooleanValue((Module)this, "Third-person weapon", true);
    public final BooleanValue thirdPersonRun = new BooleanValue((Module)this, "Third-person movement", true);
    public final BooleanValue selfOnlyRun = new BooleanValue((Module)this, "Only animate self", true);
    public final BooleanValue metallic = new BooleanValue((Module)this, "Metallic highlight", true);
    public final BooleanValue enchantGlint = new BooleanValue((Module)this, "Enchantment glint", true);
    public final DoubleValue glintStrength = new DoubleValue((Module)this, "Glint strength", 0.85, 0.1, 1.5, 2);
    public final BooleanValue sheathed = new BooleanValue((Module)this, "Sheathed form", true);
    public final BooleanValue playSounds = new BooleanValue((Module)this, "Weapon sounds", true);
    public final DoubleValue soundVolume = new DoubleValue((Module)this, "Weapon sound volume", 0.85, 0.0, 1.5, 2);
    public final StringValue inspectKey = new StringValue((Module)this, "Inspect weapon key", "Y", new String[]{"Y", "R", "F", "G", "H", "V", "X", "Z", "None"});
    public final DoubleValue weaponScale = new DoubleValue((Module)this, "Weapon scale", 1.0, 0.5, 1.8, 2);
    public final DoubleValue handScale = new DoubleValue((Module)this, "Hand scale", 1.0, 0.6, 1.5, 2);
    public final DoubleValue animationSpeed = new DoubleValue((Module)this, "Weapon animation speed", 1.0, 0.5, 2.0, 2);
    public final DoubleValue attackAnimationLimit = new DoubleValue((Module)this, "Attack animation limit", 20.0, 1.0, 20.0, 0);
    private final WeaponAnimationController animation = new WeaponAnimationController();
    private final BlockDeltaAssetManager assets = BlockDeltaAssetManager.getInstance();
    private EntityPlayerSP lastPlayer;
    private boolean lastSwing;
    private int lastSwingTick;
    private int lastDirectAttackTick = Integer.MIN_VALUE;
    private boolean inspectHeld;
    private AbstractClientPlayer posedPlayer;
    private PlayerMotionPose displayedPose;

    public WeaponModel() {
        super("WeaponModel", "Waffenmodell", new Color(62, 132, 255), Categorys.RENDER);
    }

    public void onEnable() {
        this.resetMotion();
        if (!BlockDeltaPaths.hasModels()) {
            System.out.println("[WeaponModel] Missing config/model/blockdelta-config-assets.zip");
        }
    }

    public void onDisable() {
        this.resetMotion();
        this.assets.reloadAll();
    }

    public void updateEventSubscriptions() {
        this.toggleEventSubscription(1);
        this.toggleEventSubscription(40);
    }

    public void onAttackEntity(EventAttackEntity event) {
        block5: {
            block4: {
                if (WeaponModel.mc.thePlayer == null) break block4;
                if (this.replaces((AbstractClientPlayer)WeaponModel.mc.thePlayer)) break block5;
            }
            return;
        }
        this.lastDirectAttackTick = WeaponModel.mc.thePlayer.ticksExisted;
        BlockDeltaAssetManager.LoadedWeapon loaded = this.updateWeapon(WeaponModel.mc.thePlayer);
        if (loaded != null) {
            this.animation.triggerAttack(loaded, (int)this.attackAnimationLimit.getValue());
        }
    }

    public void onTick2() {
        int key;
        boolean pressed;
        EntityPlayerSP player;
        block9: {
            block8: {
                if (!this.isToggled()) {
                    return;
                }
                player = WeaponModel.mc.thePlayer;
                if (this.lastPlayer != player) {
                    this.resetMotion();
                    this.lastPlayer = player;
                }
                if (player == null) break block8;
                if (WeaponModel.mc.theWorld == null) break block8;
                if (!mc.isGamePaused()) break block9;
            }
            return;
        }
        BlockDeltaAssetManager.LoadedWeapon loaded = this.updateWeapon(player);
        boolean freshSwing = player.isSwingInProgress && (!this.lastSwing || player.swingProgressInt < this.lastSwingTick);
        this.lastSwing = player.isSwingInProgress;
        this.lastSwingTick = player.swingProgressInt;
        if (loaded != null && freshSwing && player.ticksExisted - 1 > this.lastDirectAttackTick) {
            this.animation.triggerAttack(loaded, (int)this.attackAnimationLimit.getValue());
        }
        boolean bl = pressed = (key = INSPECT_KEYS[this.inspectKey.getSelectedIndex()]) != 0 && Keyboard.isCreated() && Keyboard.isKeyDown((int)key);
        if (loaded != null && this.firstPerson.getValue()) {
            if (WeaponModel.mc.currentScreen == null && pressed && !this.inspectHeld) {
                this.animation.triggerInspect(loaded);
            }
        }
        this.inspectHeld = pressed;
        this.animation.tickSounds(loaded, this.playSounds.getValue(), (float)this.soundVolume.getValue(), this.speed());
        this.animation.advance(loaded, this.speed());
    }

    public boolean canRenderFirstPerson(EntityPlayerSP player) {
        if (!(this.isToggled() && this.firstPerson.getValue() && this.replaces((AbstractClientPlayer)player))) {
            return false;
        }
        BlockDeltaAssetManager.LoadedWeapon loaded = this.assets.getWeapon(this.weaponId());
        return loaded != null && loaded.firstPersonModel != null && loaded.handTracks != null;
    }

    public boolean renderFirstPerson(EntityPlayerSP player, float partialTicks) {
        BlockDeltaAssetManager.LoadedWeapon loaded = this.updateWeapon(player);
        if (loaded == null || loaded.firstPersonModel == null || loaded.handTracks == null) {
            return false;
        }
        WeaponAnimationSet.HandPose pose = this.animation.evaluateFirstPerson(loaded, this.speed());
        if (pose == null) {
            return false;
        }
        FirstPersonWeaponRenderer.render((AbstractClientPlayer)player, loaded, pose, this.animation.getCurrentClip(), this.animation.getCurrentElapsedSeconds() * (double)this.speed(), this.metallic.getValue(), this.glint(player.getHeldItem()), (float)this.weaponScale.getValue(), (float)this.handScale.getValue(), true, player.getBrightness(partialTicks));
        return true;
    }

    public boolean renderPlayerPose(ModelPlayer model, AbstractClientPlayer player, float limbSwing, float limbAmount, float age, float yaw, float pitch, float scale) {
        if (!this.isToggled()) {
            return false;
        }
        boolean isSelf = player == WeaponModel.mc.thePlayer;
        boolean movement = this.thirdPersonRun.getValue() && (!this.selfOnlyRun.getValue() || isSelf);
        boolean weaponPose = this.thirdPersonWeapon.getValue() && this.replaces(player) && this.assets.getWeapon(this.weaponId()) != null;
        this.posedPlayer = player;
        this.displayedPose = PlayerMotionController.evaluate(player, age - (float)player.ticksExisted, movement, weaponPose, weaponPose ? this.weaponId() : null, this.animation.getCurrentClip(), this.animation.getCurrentElapsedSeconds(), this.speed());
        if (this.displayedPose == null) {
            return false;
        }
        model.setRotationAngles(limbSwing, limbAmount, age, yaw, pitch, scale, (Entity)player);
        ThirdPersonWeaponRenderer.drawPose(model, this.displayedPose, yaw, pitch, scale);
        return true;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public boolean renderThirdPerson(ModelBiped model, AbstractClientPlayer player, float partialTicks) {
        if (!this.isToggled() || !this.thirdPersonWeapon.getValue() || !this.replaces(player) || player.isInvisible()) {
            return false;
        }
        BlockDeltaAssetManager.LoadedWeapon loaded = this.assets.getWeapon(this.weaponId());
        if (loaded == null || loaded.worldModel == null) {
            return false;
        }
        PlayerMotionPose pose = this.posedPlayer == player ? this.displayedPose : null;
        GlStateManager.pushMatrix();
        try {
            ThirdPersonWeaponRenderer.drawWeapon(model, pose, loaded, this.animation.getCurrentClip(), this.animation.getCurrentElapsedSeconds() * (double)this.speed(), (float)this.weaponScale.getValue(), this.metallic.getValue(), this.glint(player.getHeldItem()), player.getBrightness(partialTicks), player.isSneaking());
        }
        finally {
            GlStateManager.popMatrix();
        }
        return true;
    }

    private BlockDeltaAssetManager.LoadedWeapon updateWeapon(EntityPlayerSP player) {
        String id = this.weaponId();
        boolean holding = this.replaces((AbstractClientPlayer)player) && (this.firstPerson.getValue() || this.thirdPersonWeapon.getValue());
        BlockDeltaAssetManager.LoadedWeapon loaded = holding ? this.assets.getWeapon(id) : null;
        this.animation.setPreferSheathedForm(this.sheathed.getValue());
        this.animation.updateHeldWeapon(id, loaded);
        return loaded;
    }

    private String weaponId() {
        return this.weapon.getSelectedValue().substring(0, 3);
    }

    private float speed() {
        return (float)this.animationSpeed.getValue();
    }

    /*
     * Enabled force condition propagation
     * Lifted jumps to return sites
     */
    private boolean replaces(AbstractClientPlayer player) {
        if (player == null) return false;
        if (player != WeaponModel.mc.thePlayer) return false;
        if (player.isSpectator()) return false;
        if (!WeaponModel.isMeleeWeapon(player.getHeldItem())) return false;
        return true;
    }

    private static boolean isMeleeWeapon(ItemStack stack) {
        return stack != null && stack.stackSize > 0 && (stack.getItem() instanceof ItemSword || stack.getItem() instanceof ItemAxe);
    }

    private float glint(ItemStack stack) {
        return this.enchantGlint.getValue() && stack != null && stack.hasEffect() ? (float)this.glintStrength.getValue() : 0.0f;
    }

    private void resetMotion() {
        this.animation.reset();
        PlayerMotionController.clear();
        this.posedPlayer = null;
        this.displayedPose = null;
        this.lastSwing = false;
        this.lastDirectAttackTick = Integer.MIN_VALUE;
        this.inspectHeld = false;
    }

    public String getInfo() {
        return this.weaponId();
    }
}

