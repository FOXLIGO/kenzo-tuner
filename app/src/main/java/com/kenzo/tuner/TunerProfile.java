package com.kenzo.tuner;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Complete hardware tuning profile with JSON serialization and safety guardrails.
 */
public final class TunerProfile {

    public String id;
    public String name;
    public boolean builtIn;

    // CPU
    public long littleMinKhz;
    public long littleMaxKhz;
    public long bigMinKhz;
    public long bigMaxKhz;
    // cores[0] is ALWAYS true (cpu0 cannot be offlined)
    public boolean[] coresOnline = new boolean[]{true, true, true, true, true, true};
    public boolean touchboost;

    // GPU (Adreno 510)
    public long gpuMinHz;
    public long gpuMaxHz;
    public String gpuGovernor;
    public int adrenoboost; // 0..3

    // RAM / Bus
    public long cpubwMin;
    public long cpubwMax;
    public String cpubwGovernor;
    public long cciMinKhz;
    public long cciMaxKhz;
    public String cciGovernor;

    // Storage (eMMC 5.1)
    public String ioScheduler;
    public int readAheadKb;
    public boolean iostats;
    public boolean clkScaling;

    // Charging (PMI8952)
    public boolean chargingEnabled;
    public int usbCurrentMaxMa; // clamped 300..2000

    public TunerProfile() {
        this.id = "custom_" + System.currentTimeMillis();
        this.name = "Custom";
        this.builtIn = false;
        this.littleMinKhz = 400000;
        this.littleMaxKhz = 1190400;
        this.bigMinKhz = 400000;
        this.bigMaxKhz = 1382400;
        this.coresOnline = new boolean[]{true, true, true, true, true, true};
        this.touchboost = false;
        this.gpuMinHz = 266666667L;
        this.gpuMaxHz = 480000000L;
        this.gpuGovernor = "msm-adreno-tz";
        this.adrenoboost = 1;
        this.cpubwMin = 805;
        this.cpubwMax = 5126;
        this.cpubwGovernor = "cpufreq";
        this.cciMinKhz = 307200;
        this.cciMaxKhz = 556800;
        this.cciGovernor = "cpufreq";
        this.ioScheduler = "bfq";
        this.readAheadKb = 512;
        this.iostats = false;
        this.clkScaling = true;
        this.chargingEnabled = true;
        this.usbCurrentMaxMa = 1500;
    }

    public TunerProfile copy(String newId, String newName, boolean asBuiltIn) {
        TunerProfile c = new TunerProfile();
        c.id = newId;
        c.name = newName;
        c.builtIn = asBuiltIn;
        c.littleMinKhz = this.littleMinKhz;
        c.littleMaxKhz = this.littleMaxKhz;
        c.bigMinKhz = this.bigMinKhz;
        c.bigMaxKhz = this.bigMaxKhz;
        c.coresOnline = this.coresOnline.clone();
        c.touchboost = this.touchboost;
        c.gpuMinHz = this.gpuMinHz;
        c.gpuMaxHz = this.gpuMaxHz;
        c.gpuGovernor = this.gpuGovernor;
        c.adrenoboost = this.adrenoboost;
        c.cpubwMin = this.cpubwMin;
        c.cpubwMax = this.cpubwMax;
        c.cpubwGovernor = this.cpubwGovernor;
        c.cciMinKhz = this.cciMinKhz;
        c.cciMaxKhz = this.cciMaxKhz;
        c.cciGovernor = this.cciGovernor;
        c.ioScheduler = this.ioScheduler;
        c.readAheadKb = this.readAheadKb;
        c.iostats = this.iostats;
        c.clkScaling = this.clkScaling;
        c.chargingEnabled = this.chargingEnabled;
        c.usbCurrentMaxMa = this.usbCurrentMaxMa;
        c.enforceConstraints();
        return c;
    }

    /**
     * Safety guardrails:
     * - cpu0 ALWAYS stays online
     * - min <= max on every subsystem
     * - adrenoboost clamped 0..3
     * - USB current clamped 300..2000 mA
     */
    public void enforceConstraints() {
        if (coresOnline == null || coresOnline.length != 6) {
            coresOnline = new boolean[]{true, true, true, true, true, true};
        }
        coresOnline[0] = true; // NEVER offline cpu0

        littleMinKhz = HardwareConstants.nearestFreq(littleMinKhz, HardwareConstants.LITTLE_FREQS_KHZ);
        littleMaxKhz = HardwareConstants.nearestFreq(littleMaxKhz, HardwareConstants.LITTLE_FREQS_KHZ);
        if (littleMinKhz > littleMaxKhz) littleMinKhz = littleMaxKhz;

        bigMinKhz = HardwareConstants.nearestFreq(bigMinKhz, HardwareConstants.BIG_FREQS_KHZ);
        bigMaxKhz = HardwareConstants.nearestFreq(bigMaxKhz, HardwareConstants.BIG_FREQS_KHZ);
        if (bigMinKhz > bigMaxKhz) bigMinKhz = bigMaxKhz;

        gpuMinHz = HardwareConstants.nearestFreq(gpuMinHz, HardwareConstants.GPU_FREQS_HZ);
        gpuMaxHz = HardwareConstants.nearestFreq(gpuMaxHz, HardwareConstants.GPU_FREQS_HZ);
        if (gpuMinHz > gpuMaxHz) gpuMinHz = gpuMaxHz;

        if (adrenoboost < 0) adrenoboost = 0;
        if (adrenoboost > 3) adrenoboost = 3;

        cpubwMin = HardwareConstants.nearestFreq(cpubwMin, HardwareConstants.CPUBW_FREQS_MBS);
        cpubwMax = HardwareConstants.nearestFreq(cpubwMax, HardwareConstants.CPUBW_FREQS_MBS);
        if (cpubwMin > cpubwMax) cpubwMin = cpubwMax;

        cciMinKhz = HardwareConstants.nearestFreq(cciMinKhz, HardwareConstants.CCI_FREQS_KHZ);
        cciMaxKhz = HardwareConstants.nearestFreq(cciMaxKhz, HardwareConstants.CCI_FREQS_KHZ);
        if (cciMinKhz > cciMaxKhz) cciMinKhz = cciMaxKhz;

        if (usbCurrentMaxMa < 300) usbCurrentMaxMa = 300;
        if (usbCurrentMaxMa > 2000) usbCurrentMaxMa = 2000;

        if (readAheadKb < 128) readAheadKb = 128;
        if (readAheadKb > 2048) readAheadKb = 2048;
        if (gpuGovernor == null || gpuGovernor.isEmpty()) gpuGovernor = "msm-adreno-tz";
        if (cpubwGovernor == null || cpubwGovernor.isEmpty()) cpubwGovernor = "cpufreq";
        if (cciGovernor == null || cciGovernor.isEmpty()) cciGovernor = "cpufreq";
        if (ioScheduler == null || ioScheduler.isEmpty()) ioScheduler = "bfq";
    }

    public int activeCoreCount() {
        int n = 1; // cpu0 always online
        for (int i = 1; i < 6; i++) {
            if (coresOnline[i]) n++;
        }
        return n;
    }

    public String summaryLine() {
        return activeCoreCount() + "c · L≤" + HardwareConstants.fmtMhzFromKhz(littleMaxKhz)
                + " · B≤" + HardwareConstants.fmtMhzFromKhz(bigMaxKhz)
                + " · G≤" + HardwareConstants.fmtMhzFromHz(gpuMaxHz)
                + " · " + ioScheduler;
    }

    public JSONObject toJson() throws JSONException {
        enforceConstraints();
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("name", name);
        o.put("builtIn", builtIn);
        o.put("littleMinKhz", littleMinKhz);
        o.put("littleMaxKhz", littleMaxKhz);
        o.put("bigMinKhz", bigMinKhz);
        o.put("bigMaxKhz", bigMaxKhz);
        JSONArray cores = new JSONArray();
        for (int i = 0; i < 6; i++) cores.put(i == 0 || coresOnline[i]);
        o.put("coresOnline", cores);
        o.put("touchboost", touchboost);
        o.put("gpuMinHz", gpuMinHz);
        o.put("gpuMaxHz", gpuMaxHz);
        o.put("gpuGovernor", gpuGovernor);
        o.put("adrenoboost", adrenoboost);
        o.put("cpubwMin", cpubwMin);
        o.put("cpubwMax", cpubwMax);
        o.put("cpubwGovernor", cpubwGovernor);
        o.put("cciMinKhz", cciMinKhz);
        o.put("cciMaxKhz", cciMaxKhz);
        o.put("cciGovernor", cciGovernor);
        o.put("ioScheduler", ioScheduler);
        o.put("readAheadKb", readAheadKb);
        o.put("iostats", iostats);
        o.put("clkScaling", clkScaling);
        o.put("chargingEnabled", chargingEnabled);
        o.put("usbCurrentMaxMa", usbCurrentMaxMa);
        return o;
    }

    public static TunerProfile fromJson(JSONObject o) {
        TunerProfile p = new TunerProfile();
        p.id = o.optString("id", p.id);
        p.name = o.optString("name", p.name);
        p.builtIn = o.optBoolean("builtIn", false);
        p.littleMinKhz = o.optLong("littleMinKhz", p.littleMinKhz);
        p.littleMaxKhz = o.optLong("littleMaxKhz", p.littleMaxKhz);
        p.bigMinKhz = o.optLong("bigMinKhz", p.bigMinKhz);
        p.bigMaxKhz = o.optLong("bigMaxKhz", p.bigMaxKhz);
        JSONArray cores = o.optJSONArray("coresOnline");
        if (cores != null && cores.length() == 6) {
            for (int i = 0; i < 6; i++) {
                p.coresOnline[i] = i == 0 || cores.optBoolean(i, true);
            }
        }
        p.touchboost = o.optBoolean("touchboost", p.touchboost);
        p.gpuMinHz = o.optLong("gpuMinHz", p.gpuMinHz);
        p.gpuMaxHz = o.optLong("gpuMaxHz", p.gpuMaxHz);
        p.gpuGovernor = o.optString("gpuGovernor", p.gpuGovernor);
        p.adrenoboost = o.optInt("adrenoboost", p.adrenoboost);
        p.cpubwMin = o.optLong("cpubwMin", p.cpubwMin);
        p.cpubwMax = o.optLong("cpubwMax", p.cpubwMax);
        p.cpubwGovernor = o.optString("cpubwGovernor", p.cpubwGovernor);
        p.cciMinKhz = o.optLong("cciMinKhz", p.cciMinKhz);
        p.cciMaxKhz = o.optLong("cciMaxKhz", p.cciMaxKhz);
        p.cciGovernor = o.optString("cciGovernor", p.cciGovernor);
        p.ioScheduler = o.optString("ioScheduler", p.ioScheduler);
        p.readAheadKb = o.optInt("readAheadKb", p.readAheadKb);
        p.iostats = o.optBoolean("iostats", p.iostats);
        p.clkScaling = o.optBoolean("clkScaling", p.clkScaling);
        p.chargingEnabled = o.optBoolean("chargingEnabled", p.chargingEnabled);
        p.usbCurrentMaxMa = o.optInt("usbCurrentMaxMa", p.usbCurrentMaxMa);
        p.enforceConstraints();
        return p;
    }
}
