package com.kenzo.tuner;

/**
 * Live-verified sysfs hardware map for Xiaomi Redmi Note 3 (kenzo)
 * KenzoOS v2.0.2 (Android 8.1 Oreo, API 27) / Kernel 3.10.108
 */
public final class HardwareConstants {

    private HardwareConstants() {}

    // CPU paths
    public static final String CPU0_MIN = "/sys/devices/system/cpu/cpu0/cpufreq/scaling_min_freq";
    public static final String CPU0_MAX = "/sys/devices/system/cpu/cpu0/cpufreq/scaling_max_freq";
    public static final String CPU0_CUR = "/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq";
    public static final String CPU4_MIN = "/sys/devices/system/cpu/cpu4/cpufreq/scaling_min_freq";
    public static final String CPU4_MAX = "/sys/devices/system/cpu/cpu4/cpufreq/scaling_max_freq";
    public static final String CPU4_CUR = "/sys/devices/system/cpu/cpu4/cpufreq/scaling_cur_freq";
    public static final String CPU_ONLINE_FMT = "/sys/devices/system/cpu/cpu%d/online";
    public static final String MSM_PERF_MIN = "/sys/module/msm_performance/parameters/cpu_min_freq";
    public static final String MSM_PERF_MAX = "/sys/module/msm_performance/parameters/cpu_max_freq";
    public static final String TOUCHBOOST = "/sys/module/msm_performance/parameters/touchboost";

    // GPU paths (Adreno 510)
    public static final String GPU_BASE = "/sys/class/kgsl/kgsl-3d0/devfreq/";
    public static final String GPU_MIN = GPU_BASE + "min_freq";
    public static final String GPU_MAX = GPU_BASE + "max_freq";
    public static final String GPU_CUR = GPU_BASE + "cur_freq";
    public static final String GPU_GOV = GPU_BASE + "governor";
    public static final String GPU_ADRENOBOOST = GPU_BASE + "adrenoboost";

    // RAM / DDR bus paths
    public static final String CPUBW_BASE = "/sys/class/devfreq/cpubw/";
    public static final String CPUBW_MIN = CPUBW_BASE + "min_freq";
    public static final String CPUBW_MAX = CPUBW_BASE + "max_freq";
    public static final String CPUBW_CUR = CPUBW_BASE + "cur_freq";
    public static final String CPUBW_GOV = CPUBW_BASE + "governor";

    public static final String CCI_BASE = "/sys/class/devfreq/qcom,cci.48/";
    public static final String CCI_MIN = CCI_BASE + "min_freq";
    public static final String CCI_MAX = CCI_BASE + "max_freq";
    public static final String CCI_CUR = CCI_BASE + "cur_freq";
    public static final String CCI_GOV = CCI_BASE + "governor";

    // Storage paths (Samsung BJNB4R eMMC 5.1)
    public static final String EMMC_SCHEDULER = "/sys/block/mmcblk0/queue/scheduler";
    public static final String EMMC_READ_AHEAD = "/sys/block/mmcblk0/queue/read_ahead_kb";
    public static final String EMMC_IOSTATS = "/sys/block/mmcblk0/queue/iostats";
    public static final String EMMC_CLK_SCALING = "/sys/class/mmc_host/mmc0/clk_scaling/enable";

    // Charging & Battery paths (PMI8952 / qpnp-smbcharger)
    public static final String BAT_CAPACITY = "/sys/class/power_supply/battery/capacity";
    public static final String BAT_CURRENT_NOW = "/sys/class/power_supply/battery/current_now";
    public static final String BAT_VOLTAGE_NOW = "/sys/class/power_supply/battery/voltage_now";
    public static final String BAT_TEMP = "/sys/class/power_supply/battery/temp";
    public static final String BAT_STATUS = "/sys/class/power_supply/battery/status";
    public static final String BAT_HEALTH = "/sys/class/power_supply/battery/health";
    public static final String BAT_CHARGING_EN = "/sys/class/power_supply/battery/charging_enabled";
    public static final String BAT_CHARGING_EN2 = "/sys/class/power_supply/battery/battery_charging_enabled";
    public static final String USB_CURRENT_MAX = "/sys/class/power_supply/usb/current_max";
    public static final String USB_INPUT_CURRENT_MAX = "/sys/class/power_supply/usb/input_current_max";

    // Boot script path (SukiSU-Nova service.d)
    public static final String BOOT_SCRIPT_PATH = "/data/adb/service.d/tuner_boot.sh";

    // Safety limits
    public static final int USB_CURRENT_MIN_UA = 300000;   // 300 mA
    public static final int USB_CURRENT_MAX_UA = 2000000;  // 2000 mA
    public static final int[] USB_CURRENT_PRESETS_MA = {500, 800, 1000, 1500, 2000};

    // Live-verified frequency tables
    public static final long[] LITTLE_FREQS_KHZ = {
            400000, 691200, 806400, 1017600, 1190400, 1305600, 1382400, 1401600
    };

    public static final long[] BIG_FREQS_KHZ = {
            400000, 883200, 940800, 998400, 1056000, 1113600,
            1190400, 1248000, 1305600, 1382400, 1612800, 1747200, 1804800
    };

    // Verified directly from /sys/class/kgsl/kgsl-3d0/devfreq/available_frequencies
    public static final long[] GPU_FREQS_HZ = {
            133333333L, 200000000L, 266666667L, 300000000L,
            366670000L, 432000000L, 480000000L, 550000000L, 600000000L
    };

    public static final String[] GPU_GOVERNORS = {
            "msm-adreno-tz", "powersave", "performance", "simple_ondemand", "cpufreq", "userspace"
    };

    public static final String[] ADRENOBOOST_LABELS = {
            "0 · Off", "1 · Low", "2 · Med", "3 · High"
    };

    public static final long[] CPUBW_FREQS_MBS = {
            805, 1244, 1611, 2929, 4101, 5126, 5712, 6152, 7104
    };

    public static final long[] CCI_FREQS_KHZ = {
            307200, 403200, 441600, 556800, 614400
    };

    public static final String[] BUS_GOVERNORS = {
            "cpufreq", "bw_hwmon", "simple_ondemand", "powersave", "performance", "gpubw_mon"
    };

    public static final String[] IO_SCHEDULERS = {
            "noop", "deadline", "row", "cfq", "bfq", "maple"
    };

    public static final int[] READ_AHEAD_OPTIONS = {
            128, 256, 512, 1024
    };

    public static String fmtMhzFromKhz(long khz) {
        if (khz <= 0) return "--";
        double mhz = khz / 1000.0;
        if (Math.abs(mhz - Math.rint(mhz)) < 0.05) {
            return String.format("%d", Math.round(mhz));
        }
        return String.format("%.1f", mhz);
    }

    public static String fmtMhzFromHz(long hz) {
        if (hz <= 0) return "--";
        double mhz = hz / 1_000_000.0;
        if (Math.abs(mhz - Math.rint(mhz)) < 0.05) {
            return String.format("%d", Math.round(mhz));
        }
        return String.format("%.1f", mhz);
    }

    public static long nearestFreq(long value, long[] table) {
        if (table.length == 0) return value;
        long best = table[0];
        long bestDiff = Math.abs(value - best);
        for (long v : table) {
            long d = Math.abs(value - v);
            if (d < bestDiff) {
                bestDiff = d;
                best = v;
            }
        }
        return best;
    }

    public static int indexOf(long value, long[] table) {
        int bestIdx = 0;
        long bestDiff = Long.MAX_VALUE;
        for (int i = 0; i < table.length; i++) {
            long d = Math.abs(value - table[i]);
            if (d < bestDiff) {
                bestDiff = d;
                bestIdx = i;
            }
        }
        return bestIdx;
    }

    public static int indexOf(String value, String[] table) {
        if (value == null) return 0;
        for (int i = 0; i < table.length; i++) {
            if (table[i].equalsIgnoreCase(value.trim())) return i;
        }
        return 0;
    }

    public static int indexOf(int value, int[] table) {
        int bestIdx = 0;
        int bestDiff = Integer.MAX_VALUE;
        for (int i = 0; i < table.length; i++) {
            int d = Math.abs(value - table[i]);
            if (d < bestDiff) {
                bestDiff = d;
                bestIdx = i;
            }
        }
        return bestIdx;
    }
}
