package com.kenzo.tuner;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure local JSON storage inside internal app files (zero storage permissions).
 */
public final class ProfileStore {

    private static final String FILE_NAME = "profiles.json";

    private final File file;
    private final List<TunerProfile> profiles = new ArrayList<>();
    private String activeProfileId = "builtin_balanced";
    private boolean applyOnBoot = false;

    public ProfileStore(Context context) {
        this.file = new File(context.getFilesDir(), FILE_NAME);
        load();
    }

    public static List<TunerProfile> createBuiltInDefaults() {
        List<TunerProfile> list = new ArrayList<>(4);

        // 1. Ultra Idle
        TunerProfile idle = new TunerProfile();
        idle.id = "builtin_ultra_idle";
        idle.name = "Ultra Idle";
        idle.builtIn = true;
        idle.littleMinKhz = 400000;
        idle.littleMaxKhz = 691200;
        idle.bigMinKhz = 400000;
        idle.bigMaxKhz = 883200;
        idle.coresOnline = new boolean[]{true, false, false, false, false, false};
        idle.touchboost = false;
        idle.gpuMinHz = 266666667L;
        idle.gpuMaxHz = 266666667L;
        idle.gpuGovernor = "powersave";
        idle.adrenoboost = 0;
        idle.cpubwMin = 805;
        idle.cpubwMax = 1611;
        idle.cpubwGovernor = "cpufreq";
        idle.cciMinKhz = 307200;
        idle.cciMaxKhz = 307200;
        idle.cciGovernor = "cpufreq";
        idle.ioScheduler = "noop";
        idle.readAheadKb = 128;
        idle.iostats = false;
        idle.clkScaling = true;
        idle.chargingEnabled = true;
        idle.usbCurrentMaxMa = 1000;
        idle.enforceConstraints();
        list.add(idle);

        // 2. Media / YT
        TunerProfile media = new TunerProfile();
        media.id = "builtin_media_yt";
        media.name = "Media / YT";
        media.builtIn = true;
        media.littleMinKhz = 400000;
        media.littleMaxKhz = 1017600;
        media.bigMinKhz = 400000;
        media.bigMaxKhz = 883200;
        media.coresOnline = new boolean[]{true, true, true, true, false, false};
        media.touchboost = false;
        media.gpuMinHz = 266666667L;
        media.gpuMaxHz = 300000000L;
        media.gpuGovernor = "msm-adreno-tz";
        media.adrenoboost = 0;
        media.cpubwMin = 805;
        media.cpubwMax = 2929;
        media.cpubwGovernor = "cpufreq";
        media.cciMinKhz = 307200;
        media.cciMaxKhz = 441600;
        media.cciGovernor = "cpufreq";
        media.ioScheduler = "maple";
        media.readAheadKb = 256;
        media.iostats = false;
        media.clkScaling = true;
        media.chargingEnabled = true;
        media.usbCurrentMaxMa = 1000;
        media.enforceConstraints();
        list.add(media);

        // 3. Balanced
        TunerProfile bal = new TunerProfile();
        bal.id = "builtin_balanced";
        bal.name = "Balanced";
        bal.builtIn = true;
        bal.littleMinKhz = 400000;
        bal.littleMaxKhz = 1190400;
        bal.bigMinKhz = 400000;
        bal.bigMaxKhz = 1382400;
        bal.coresOnline = new boolean[]{true, true, true, true, true, true};
        bal.touchboost = false;
        bal.gpuMinHz = 266666667L;
        bal.gpuMaxHz = 480000000L;
        bal.gpuGovernor = "msm-adreno-tz";
        bal.adrenoboost = 1;
        bal.cpubwMin = 805;
        bal.cpubwMax = 5126;
        bal.cpubwGovernor = "cpufreq";
        bal.cciMinKhz = 307200;
        bal.cciMaxKhz = 556800;
        bal.cciGovernor = "cpufreq";
        bal.ioScheduler = "bfq";
        bal.readAheadKb = 512;
        bal.iostats = false;
        bal.clkScaling = true;
        bal.chargingEnabled = true;
        bal.usbCurrentMaxMa = 1500;
        bal.enforceConstraints();
        list.add(bal);

        // 4. Gaming Max
        TunerProfile game = new TunerProfile();
        game.id = "builtin_gaming_max";
        game.name = "Gaming Max";
        game.builtIn = true;
        game.littleMinKhz = 400000;
        game.littleMaxKhz = 1401600;
        game.bigMinKhz = 400000;
        game.bigMaxKhz = 1804800;
        game.coresOnline = new boolean[]{true, true, true, true, true, true};
        game.touchboost = true;
        game.gpuMinHz = 266666667L;
        game.gpuMaxHz = 600000000L;
        game.gpuGovernor = "msm-adreno-tz";
        game.adrenoboost = 2;
        game.cpubwMin = 805;
        game.cpubwMax = 7104;
        game.cpubwGovernor = "cpufreq";
        game.cciMinKhz = 307200;
        game.cciMaxKhz = 614400;
        game.cciGovernor = "cpufreq";
        game.ioScheduler = "deadline";
        game.readAheadKb = 1024;
        game.iostats = false;
        game.clkScaling = true;
        game.chargingEnabled = true;
        game.usbCurrentMaxMa = 2000;
        game.enforceConstraints();
        list.add(game);

        return list;
    }

    public void load() {
        profiles.clear();
        if (!file.exists()) {
            profiles.addAll(createBuiltInDefaults());
            activeProfileId = "builtin_balanced";
            save();
            return;
        }
        try (FileInputStream fis = new FileInputStream(file);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = fis.read(buf)) > 0) {
                bos.write(buf, 0, n);
            }
            JSONObject root = new JSONObject(bos.toString(StandardCharsets.UTF_8.name()));
            activeProfileId = root.optString("activeProfileId", "builtin_balanced");
            applyOnBoot = root.optBoolean("applyOnBoot", false);
            JSONArray arr = root.optJSONArray("profiles");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    profiles.add(TunerProfile.fromJson(arr.getJSONObject(i)));
                }
            }
        } catch (Exception ignored) {
            profiles.clear();
        }
        if (profiles.isEmpty()) {
            profiles.addAll(createBuiltInDefaults());
            activeProfileId = "builtin_balanced";
            save();
        }
    }

    public void save() {
        try {
            JSONObject root = new JSONObject();
            root.put("activeProfileId", activeProfileId);
            root.put("applyOnBoot", applyOnBoot);
            JSONArray arr = new JSONArray();
            for (TunerProfile p : profiles) {
                arr.put(p.toJson());
            }
            root.put("profiles", arr);
            byte[] data = root.toString(2).getBytes(StandardCharsets.UTF_8);
            try (FileOutputStream fos = new FileOutputStream(file)) {
                fos.write(data);
            }
        } catch (Exception ignored) {
        }
    }

    public List<TunerProfile> getProfiles() {
        return profiles;
    }

    public String getActiveProfileId() {
        return activeProfileId;
    }

    public void setActiveProfileId(String id) {
        this.activeProfileId = id;
        save();
    }

    public boolean isApplyOnBoot() {
        return applyOnBoot;
    }

    public void setApplyOnBoot(boolean enabled) {
        this.applyOnBoot = enabled;
        save();
    }

    public TunerProfile findById(String id) {
        if (id == null) return null;
        for (TunerProfile p : profiles) {
            if (p.id.equals(id)) return p;
        }
        return null;
    }

    public TunerProfile getActiveOrFirst() {
        TunerProfile p = findById(activeProfileId);
        return p != null ? p : profiles.get(0);
    }

    public void addOrUpdate(TunerProfile profile) {
        profile.enforceConstraints();
        for (int i = 0; i < profiles.size(); i++) {
            if (profiles.get(i).id.equals(profile.id)) {
                profiles.set(i, profile);
                save();
                return;
            }
        }
        profiles.add(profile);
        save();
    }

    public boolean deleteCustom(String id) {
        for (int i = 0; i < profiles.size(); i++) {
            TunerProfile p = profiles.get(i);
            if (p.id.equals(id) && !p.builtIn) {
                profiles.remove(i);
                if (activeProfileId.equals(id)) {
                    activeProfileId = profiles.get(0).id;
                }
                save();
                return true;
            }
        }
        return false;
    }

    public void resetBuiltInDefaults() {
        List<TunerProfile> customs = new ArrayList<>();
        for (TunerProfile p : profiles) {
            if (!p.builtIn) customs.add(p);
        }
        profiles.clear();
        profiles.addAll(createBuiltInDefaults());
        profiles.addAll(customs);
        if (findById(activeProfileId) == null) {
            activeProfileId = "builtin_balanced";
        }
        save();
    }
}
