/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.Minecraft
 *  net.minecraft.client.audio.SoundCategory
 *  org.apache.logging.log4j.LogManager
 *  org.lwjgl.openal.AL
 *  org.lwjgl.openal.AL10
 */
package xyz.daikirai.render.weaponmodel;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.SoundCategory;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.AL10;
import paulscode.sound.SoundBuffer;
import paulscode.sound.codecs.CodecJOrbis;
import xyz.daikirai.render.weaponmodel.AssetInput;
import xyz.daikirai.render.weaponmodel.BlockDeltaPaths;
import xyz.daikirai.render.weaponmodel.WeaponAnimationSet;

public final class WeaponSoundEngine {
    private static final int MAX_SOURCES = 8;
    private static final WeaponSoundEngine INSTANCE = new WeaponSoundEngine();
    private String loadedWeaponId = "";
    private final Map<String, Integer> sampleBuffers = new HashMap<String, Integer>();
    private final int[] sources = new int[8];
    private final boolean[] sourceStopOnExit = new boolean[8];
    private int nextSourceIdx;
    private boolean sourcesInitialized;

    private WeaponSoundEngine() {
    }

    public static WeaponSoundEngine getInstance() {
        return INSTANCE;
    }

    public void playEvent(String weaponId, String eventId, WeaponAnimationSet.Metadata meta, float volume, boolean stopOnExit) {
        String sampleId;
        int bufferId;
        if (weaponId == null || eventId == null || meta == null || volume <= 0.001f) {
            return;
        }
        if (!WeaponSoundEngine.isOpenAlReady()) {
            return;
        }
        List<String> samples = meta.soundEventSamples.get(eventId);
        if (samples == null || samples.isEmpty()) {
            return;
        }
        if (!weaponId.equals(this.loadedWeaponId)) {
            this.clearBuffers();
            this.loadedWeaponId = weaponId;
        }
        if ((bufferId = this.getOrLoadBuffer(weaponId, sampleId = samples.size() == 1 ? samples.get(0) : samples.get(ThreadLocalRandom.current().nextInt(samples.size())))) <= 0) {
            return;
        }
        this.ensureSources();
        int idx = this.pickSourceSlot();
        int src = this.sources[idx];
        if (src <= 0) {
            return;
        }
        AL10.alSourceStop((int)src);
        AL10.alSourcei((int)src, (int)4105, (int)bufferId);
        AL10.alSourcei((int)src, (int)514, (int)1);
        AL10.alSource3f((int)src, (int)4100, (float)0.0f, (float)0.0f, (float)0.0f);
        AL10.alSourcef((int)src, (int)4106, (float)(volume * Minecraft.getMinecraft().gameSettings.getSoundLevel(SoundCategory.PLAYERS)));
        AL10.alSourcef((int)src, (int)4099, (float)1.0f);
        AL10.alSourcei((int)src, (int)4103, (int)0);
        AL10.alSourcePlay((int)src);
        this.sourceStopOnExit[idx] = stopOnExit;
    }

    public void stopSequenceSounds() {
        if (!this.sourcesInitialized || !WeaponSoundEngine.isOpenAlReady()) {
            return;
        }
        for (int i = 0; i < 8; ++i) {
            if (this.sources[i] <= 0 || !this.sourceStopOnExit[i]) continue;
            AL10.alSourceStop((int)this.sources[i]);
            this.sourceStopOnExit[i] = false;
        }
    }

    public void stopAll() {
        if (!this.sourcesInitialized || !WeaponSoundEngine.isOpenAlReady()) {
            return;
        }
        for (int i = 0; i < 8; ++i) {
            if (this.sources[i] <= 0) continue;
            AL10.alSourceStop((int)this.sources[i]);
            this.sourceStopOnExit[i] = false;
        }
    }

    public void clearBuffers() {
        this.stopAll();
        if (WeaponSoundEngine.isOpenAlReady()) {
            if (this.sourcesInitialized) {
                for (int i = 0; i < 8; ++i) {
                    if (this.sources[i] <= 0) continue;
                    AL10.alDeleteSources((int)this.sources[i]);
                }
            }
            for (int buf : this.sampleBuffers.values()) {
                if (buf <= 0) continue;
                AL10.alDeleteBuffers((int)buf);
            }
        }
        Arrays.fill(this.sources, 0);
        this.sourcesInitialized = false;
        this.sampleBuffers.clear();
        this.loadedWeaponId = "";
    }

    private int getOrLoadBuffer(String weaponId, String sampleId) {
        Integer existing = this.sampleBuffers.get(sampleId);
        if (existing != null) {
            return existing;
        }
        Path root = BlockDeltaPaths.root();
        if (root == null) {
            this.sampleBuffers.put(sampleId, -1);
            return -1;
        }
        try {
            Path oggPath = AssetInput.within(root.resolve("sounds/weapon").resolve(weaponId), sampleId + ".ogg");
            if (Files.isRegularFile(oggPath, new LinkOption[0])) {
                int buffer = WeaponSoundEngine.decode(oggPath);
                this.sampleBuffers.put(sampleId, buffer);
                return buffer;
            }
        }
        catch (Exception e) {
            LogManager.getLogger((String)"WeaponModel").warn("Could not decode sample " + sampleId, (Throwable)e);
        }
        this.sampleBuffers.put(sampleId, -1);
        return -1;
    }

    /*
     * Exception decompiling
     */
    private static int decode(Path path) throws IOException {
        CodecJOrbis codec = new CodecJOrbis();
        try (InputStream stream = Files.newInputStream(path, new OpenOption[0])) {
            URL url = new URL(null, "weaponmodel:/sample.ogg", new URLStreamHandler(){

                @Override
                protected URLConnection openConnection(URL u) {
                    return new URLConnection(u){

                        @Override
                        public void connect() {
                        }

                        @Override
                        public InputStream getInputStream() {
                            return stream;
                        }
                    };
                }
            });
            int buffer;
            if (!codec.initialize(url)) {
                buffer = -1;
            } else {
                SoundBuffer soundBuffer = codec.readAll();
                if (soundBuffer == null || soundBuffer.audioData == null) {
                    buffer = -1;
                } else {
                    int channels = soundBuffer.audioFormat.getChannels();
                    if (channels != 1 && channels != 2) {
                        buffer = -1;
                    } else {
                        ByteBuffer data = BufferUtils.createByteBuffer(soundBuffer.audioData.length);
                        data.put(soundBuffer.audioData).flip();
                        buffer = AL10.alGenBuffers();
                        AL10.alBufferData(buffer, channels == 1 ? 4353 : 4355, data, (int)soundBuffer.audioFormat.getSampleRate());
                    }
                }
            }
            return buffer;
        }
        finally {
            if (codec.initialized()) {
                codec.cleanup();
            }
        }
    }

    private void ensureSources() {
        if (this.sourcesInitialized) {
            return;
        }
        for (int i = 0; i < 8; ++i) {
            this.sources[i] = AL10.alGenSources();
        }
        this.sourcesInitialized = true;
    }

    private int pickSourceSlot() {
        for (int i = 0; i < 8; ++i) {
            int src = this.sources[i];
            if (src <= 0 || AL10.alGetSourcei((int)src, (int)4112) == 4114) continue;
            return i;
        }
        int idx = this.nextSourceIdx;
        this.nextSourceIdx = (this.nextSourceIdx + 1) % 8;
        return idx;
    }

    private static boolean isOpenAlReady() {
        try {
            return AL.isCreated();
        }
        catch (Throwable ignored) {
            return false;
        }
    }
}

