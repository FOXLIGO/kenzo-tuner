package com.kenzo.tuner;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * Ultra-fast batched single `su -c` sysfs executor.
 * Zero background services, zero wake locks, zero Android permissions.
 */
public final class SysfsEngine {

    private SysfsEngine() {}

    public static final class ShellResult {
        public final int exitCode;
        public final String output;
        public final long elapsedMs;

        public ShellResult(int exitCode, String output, long elapsedMs) {
            this.exitCode = exitCode;
            this.output = output;
            this.elapsedMs = elapsedMs;
        }

        public boolean isOk() {
            return exitCode == 0;
        }
    }

    public static final class Telemetry {
        public long cpu0CurKhz;
        public long cpu0MinKhz;
        public long cpu0MaxKhz;
        public long cpu4CurKhz;
        public long cpu4MinKhz;
        public long cpu4MaxKhz;
        public boolean[] coresOnline = new boolean[]{true, true, true, true, true, true};
        public boolean touchboost;
        public long gpuCurHz;
        public long gpuMinHz;
        public long gpuMaxHz;
        public String gpuGov = "";
        public int adrenoboost;
        public long cpubwCur;
        public long cpubwMin;
        public long cpubwMax;
        public String cpubwGov = "";
        public long cciCurKhz;
        public long cciMinKhz;
        public long cciMaxKhz;
        public String cciGov = "";
        public String ioScheduler = "";
        public int readAheadKb;
        public boolean iostats;
        public boolean clkScaling;
        public int batCapacity;
        public int batCurrentMa;
        public int batVoltageMv;
        public float batTempC;
        public String batStatus = "";
        public String batHealth = "";
        public boolean chargingEnabled = true;
        public int usbCurrentMaxMa = 500;
        public String suVersion = "";
        public boolean valid;

        public int activeCores() {
            int c = 1;
            for (int i = 1; i < 6; i++) if (coresOnline[i]) c++;
            return c;
        }

        public TunerProfile toProfile(String id, String name) {
            TunerProfile p = new TunerProfile();
            p.id = id;
            p.name = name;
            p.builtIn = false;
            if (cpu0MinKhz > 0) p.littleMinKhz = cpu0MinKhz;
            if (cpu0MaxKhz > 0) p.littleMaxKhz = cpu0MaxKhz;
            if (cpu4MinKhz > 0) p.bigMinKhz = cpu4MinKhz;
            if (cpu4MaxKhz > 0) p.bigMaxKhz = cpu4MaxKhz;
            p.coresOnline = coresOnline.clone();
            p.touchboost = touchboost;
            if (gpuMinHz > 0) p.gpuMinHz = gpuMinHz;
            if (gpuMaxHz > 0) p.gpuMaxHz = gpuMaxHz;
            if (!gpuGov.isEmpty()) p.gpuGovernor = gpuGov;
            p.adrenoboost = adrenoboost;
            if (cpubwMin > 0) p.cpubwMin = cpubwMin;
            if (cpubwMax > 0) p.cpubwMax = cpubwMax;
            if (!cpubwGov.isEmpty()) p.cpubwGovernor = cpubwGov;
            if (cciMinKhz > 0) p.cciMinKhz = cciMinKhz;
            if (cciMaxKhz > 0) p.cciMaxKhz = cciMaxKhz;
            if (!cciGov.isEmpty()) p.cciGovernor = cciGov;
            if (!ioScheduler.isEmpty()) p.ioScheduler = ioScheduler;
            if (readAheadKb > 0) p.readAheadKb = readAheadKb;
            p.iostats = iostats;
            p.clkScaling = clkScaling;
            p.chargingEnabled = chargingEnabled;
            p.usbCurrentMaxMa = usbCurrentMaxMa > 0 ? usbCurrentMaxMa : 1000;
            p.enforceConstraints();
            return p;
        }
    }

    public static ShellResult runSu(String script) {
        long start = System.nanoTime();
        Process proc = null;
        StringBuilder out = new StringBuilder(512);
        try {
            proc = Runtime.getRuntime().exec(new String[]{"su"});
            DataOutputStream os = new DataOutputStream(proc.getOutputStream());
            os.write(script.getBytes(StandardCharsets.UTF_8));
            if (!script.endsWith("\n")) os.write('\n');
            os.write("exit\n".getBytes(StandardCharsets.UTF_8));
            os.flush();

            BufferedReader br = new BufferedReader(new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8));
            String line;
            while ((line = br.readLine()) != null) {
                out.append(line).append('\n');
            }
            int code = proc.waitFor();
            long ms = (System.nanoTime() - start) / 1_000_000L;
            return new ShellResult(code, out.toString(), ms);
        } catch (Exception e) {
            long ms = (System.nanoTime() - start) / 1_000_000L;
            return new ShellResult(-1, e.getMessage() == null ? "su error" : e.getMessage(), ms);
        } finally {
            if (proc != null) proc.destroy();
        }
    }

    public static String checkRootVersion() {
        ShellResult res = runSu("su -v 2>/dev/null || id");
        if (!res.isOk()) return null;
        String t = res.output.trim();
        return t.isEmpty() ? "Root" : t.split("\n")[0].trim();
    }

    public static Telemetry readTelemetry() {
        String cmd = ""
                + "echo c0c=$(cat " + HardwareConstants.CPU0_CUR + " 2>/dev/null)\n"
                + "echo c0n=$(cat " + HardwareConstants.CPU0_MIN + " 2>/dev/null)\n"
                + "echo c0x=$(cat " + HardwareConstants.CPU0_MAX + " 2>/dev/null)\n"
                + "echo c4c=$(cat " + HardwareConstants.CPU4_CUR + " 2>/dev/null)\n"
                + "echo c4n=$(cat " + HardwareConstants.CPU4_MIN + " 2>/dev/null)\n"
                + "echo c4x=$(cat " + HardwareConstants.CPU4_MAX + " 2>/dev/null)\n"
                + "echo co1=$(cat /sys/devices/system/cpu/cpu1/online 2>/dev/null)\n"
                + "echo co2=$(cat /sys/devices/system/cpu/cpu2/online 2>/dev/null)\n"
                + "echo co3=$(cat /sys/devices/system/cpu/cpu3/online 2>/dev/null)\n"
                + "echo co4=$(cat /sys/devices/system/cpu/cpu4/online 2>/dev/null)\n"
                + "echo co5=$(cat /sys/devices/system/cpu/cpu5/online 2>/dev/null)\n"
                + "echo tb=$(cat " + HardwareConstants.TOUCHBOOST + " 2>/dev/null)\n"
                + "echo gc=$(cat " + HardwareConstants.GPU_CUR + " 2>/dev/null)\n"
                + "echo gn=$(cat " + HardwareConstants.GPU_MIN + " 2>/dev/null)\n"
                + "echo gx=$(cat " + HardwareConstants.GPU_MAX + " 2>/dev/null)\n"
                + "echo gg=$(cat " + HardwareConstants.GPU_GOV + " 2>/dev/null)\n"
                + "echo ga=$(cat " + HardwareConstants.GPU_ADRENOBOOST + " 2>/dev/null)\n"
                + "echo bc=$(cat " + HardwareConstants.CPUBW_CUR + " 2>/dev/null)\n"
                + "echo bn=$(cat " + HardwareConstants.CPUBW_MIN + " 2>/dev/null)\n"
                + "echo bx=$(cat " + HardwareConstants.CPUBW_MAX + " 2>/dev/null)\n"
                + "echo bg=$(cat " + HardwareConstants.CPUBW_GOV + " 2>/dev/null)\n"
                + "echo cc=$(cat " + HardwareConstants.CCI_CUR + " 2>/dev/null)\n"
                + "echo cn=$(cat " + HardwareConstants.CCI_MIN + " 2>/dev/null)\n"
                + "echo cx=$(cat " + HardwareConstants.CCI_MAX + " 2>/dev/null)\n"
                + "echo cg=$(cat " + HardwareConstants.CCI_GOV + " 2>/dev/null)\n"
                + "echo io=$(cat " + HardwareConstants.EMMC_SCHEDULER + " 2>/dev/null)\n"
                + "echo ra=$(cat " + HardwareConstants.EMMC_READ_AHEAD + " 2>/dev/null)\n"
                + "echo is=$(cat " + HardwareConstants.EMMC_IOSTATS + " 2>/dev/null)\n"
                + "echo cs=$(cat " + HardwareConstants.EMMC_CLK_SCALING + " 2>/dev/null)\n"
                + "echo bp=$(cat " + HardwareConstants.BAT_CAPACITY + " 2>/dev/null)\n"
                + "echo bi=$(cat " + HardwareConstants.BAT_CURRENT_NOW + " 2>/dev/null)\n"
                + "echo bv=$(cat " + HardwareConstants.BAT_VOLTAGE_NOW + " 2>/dev/null)\n"
                + "echo bt=$(cat " + HardwareConstants.BAT_TEMP + " 2>/dev/null)\n"
                + "echo bs=$(cat " + HardwareConstants.BAT_STATUS + " 2>/dev/null)\n"
                + "echo bh=$(cat " + HardwareConstants.BAT_HEALTH + " 2>/dev/null)\n"
                + "echo ce=$(cat " + HardwareConstants.BAT_CHARGING_EN + " 2>/dev/null)\n"
                + "echo uc=$(cat " + HardwareConstants.USB_CURRENT_MAX + " 2>/dev/null)\n"
                + "echo sv=$(su -v 2>/dev/null)\n";

        ShellResult res = runSu(cmd);
        Telemetry t = new Telemetry();
        if (!res.isOk()) return t;
        t.valid = true;

        for (String line : res.output.split("\n")) {
            int eq = line.indexOf('=');
            if (eq <= 0) continue;
            String k = line.substring(0, eq).trim();
            String v = line.substring(eq + 1).trim();
            if (v.isEmpty()) continue;
            switch (k) {
                case "c0c": t.cpu0CurKhz = parseLong(v); break;
                case "c0n": t.cpu0MinKhz = parseLong(v); break;
                case "c0x": t.cpu0MaxKhz = parseLong(v); break;
                case "c4c": t.cpu4CurKhz = parseLong(v); break;
                case "c4n": t.cpu4MinKhz = parseLong(v); break;
                case "c4x": t.cpu4MaxKhz = parseLong(v); break;
                case "co1": t.coresOnline[1] = "1".equals(v); break;
                case "co2": t.coresOnline[2] = "1".equals(v); break;
                case "co3": t.coresOnline[3] = "1".equals(v); break;
                case "co4": t.coresOnline[4] = "1".equals(v); break;
                case "co5": t.coresOnline[5] = "1".equals(v); break;
                case "tb": t.touchboost = "1".equals(v); break;
                case "gc": t.gpuCurHz = parseLong(v); break;
                case "gn": t.gpuMinHz = parseLong(v); break;
                case "gx": t.gpuMaxHz = parseLong(v); break;
                case "gg": t.gpuGov = v; break;
                case "ga": t.adrenoboost = (int) parseLong(v); break;
                case "bc": t.cpubwCur = parseLong(v); break;
                case "bn": t.cpubwMin = parseLong(v); break;
                case "bx": t.cpubwMax = parseLong(v); break;
                case "bg": t.cpubwGov = v; break;
                case "cc": t.cciCurKhz = parseLong(v); break;
                case "cn": t.cciMinKhz = parseLong(v); break;
                case "cx": t.cciMaxKhz = parseLong(v); break;
                case "cg": t.cciGov = v; break;
                case "io": t.ioScheduler = parseActiveBracket(v); break;
                case "ra": t.readAheadKb = (int) parseLong(v); break;
                case "is": t.iostats = "1".equals(v); break;
                case "cs": t.clkScaling = "1".equals(v); break;
                case "bp": t.batCapacity = (int) parseLong(v); break;
                case "bi": t.batCurrentMa = (int) (parseLong(v) / 1000L); break;
                case "bv": t.batVoltageMv = (int) (parseLong(v) / 1000L); break;
                case "bt": t.batTempC = parseLong(v) / 10.0f; break;
                case "bs": t.batStatus = v; break;
                case "bh": t.batHealth = v; break;
                case "ce": t.chargingEnabled = !"0".equals(v); break;
                case "uc": t.usbCurrentMaxMa = (int) (parseLong(v) / 1000L); break;
                case "sv": t.suVersion = v; break;
                default: break;
            }
        }
        return t;
    }

    /**
     * Generates a clean Unix LF shell snippet that applies a profile safely.
     */
    public static String buildApplyScript(TunerProfile p) {
        p.enforceConstraints();
        int usbUa = Math.max(HardwareConstants.USB_CURRENT_MIN_UA,
                Math.min(HardwareConstants.USB_CURRENT_MAX_UA, p.usbCurrentMaxMa * 1000));

        String msmMin = String.format(
                "0:%d 1:%d 2:%d 3:%d 4:%d 5:%d",
                p.littleMinKhz, p.littleMinKhz, p.littleMinKhz, p.littleMinKhz,
                p.bigMinKhz, p.bigMinKhz
        );
        String msmMax = String.format(
                "0:%d 1:%d 2:%d 3:%d 4:%d 5:%d",
                p.littleMaxKhz, p.littleMaxKhz, p.littleMaxKhz, p.littleMaxKhz,
                p.bigMaxKhz, p.bigMaxKhz
        );

        StringBuilder sb = new StringBuilder(1400);
        // Helper to write safely without aborting batch if a node is momentarily busy
        sb.append("w() { [ -e \"$2\" ] && echo \"$1\" > \"$2\" 2>/dev/null || true; }\n");

        // 1. Bring cpu4 online temporarily if needed to update big cluster freqs safely
        sb.append("w 1 /sys/devices/system/cpu/cpu4/online\n");

        // 2. Sync msm_performance min/max + touchboost
        sb.append("w \"").append(msmMax).append("\" ").append(HardwareConstants.MSM_PERF_MAX).append('\n');
        sb.append("w \"").append(msmMin).append("\" ").append(HardwareConstants.MSM_PERF_MIN).append('\n');
        sb.append("w ").append(p.touchboost ? 1 : 0).append(' ').append(HardwareConstants.TOUCHBOOST).append('\n');

        // 3. Little cluster scaling bounds (set max first & min second, then re-enforce max)
        sb.append("w ").append(p.littleMaxKhz).append(' ').append(HardwareConstants.CPU0_MAX).append('\n');
        sb.append("w ").append(p.littleMinKhz).append(' ').append(HardwareConstants.CPU0_MIN).append('\n');
        sb.append("w ").append(p.littleMaxKhz).append(' ').append(HardwareConstants.CPU0_MAX).append('\n');

        // 4. Big cluster scaling bounds
        sb.append("w ").append(p.bigMaxKhz).append(' ').append(HardwareConstants.CPU4_MAX).append('\n');
        sb.append("w ").append(p.bigMinKhz).append(' ').append(HardwareConstants.CPU4_MIN).append('\n');
        sb.append("w ").append(p.bigMaxKhz).append(' ').append(HardwareConstants.CPU4_MAX).append('\n');

        // 5. Core hotplug (cpu1-5; NEVER touch cpu0)
        for (int i = 1; i <= 5; i++) {
            sb.append("w ").append(p.coresOnline[i] ? 1 : 0)
                    .append(" /sys/devices/system/cpu/cpu").append(i).append("/online\n");
        }

        // 6. GPU (Adreno 510)
        sb.append("w ").append(p.gpuGovernor).append(' ').append(HardwareConstants.GPU_GOV).append('\n');
        sb.append("w ").append(p.gpuMaxHz).append(' ').append(HardwareConstants.GPU_MAX).append('\n');
        sb.append("w ").append(p.gpuMinHz).append(' ').append(HardwareConstants.GPU_MIN).append('\n');
        sb.append("w ").append(p.gpuMaxHz).append(' ').append(HardwareConstants.GPU_MAX).append('\n');
        sb.append("w ").append(p.adrenoboost).append(' ').append(HardwareConstants.GPU_ADRENOBOOST).append('\n');

        // 7. RAM / DDR Bus
        sb.append("w ").append(p.cpubwGovernor).append(' ').append(HardwareConstants.CPUBW_GOV).append('\n');
        sb.append("w ").append(p.cpubwMax).append(' ').append(HardwareConstants.CPUBW_MAX).append('\n');
        sb.append("w ").append(p.cpubwMin).append(' ').append(HardwareConstants.CPUBW_MIN).append('\n');
        sb.append("w ").append(p.cpubwMax).append(' ').append(HardwareConstants.CPUBW_MAX).append('\n');

        sb.append("w ").append(p.cciGovernor).append(' ').append(HardwareConstants.CCI_GOV).append('\n');
        sb.append("w ").append(p.cciMaxKhz).append(' ').append(HardwareConstants.CCI_MAX).append('\n');
        sb.append("w ").append(p.cciMinKhz).append(' ').append(HardwareConstants.CCI_MIN).append('\n');
        sb.append("w ").append(p.cciMaxKhz).append(' ').append(HardwareConstants.CCI_MAX).append('\n');

        // 8. Storage (eMMC 5.1)
        sb.append("w ").append(p.ioScheduler).append(' ').append(HardwareConstants.EMMC_SCHEDULER).append('\n');
        sb.append("w ").append(p.readAheadKb).append(' ').append(HardwareConstants.EMMC_READ_AHEAD).append('\n');
        sb.append("w ").append(p.iostats ? 1 : 0).append(' ').append(HardwareConstants.EMMC_IOSTATS).append('\n');
        sb.append("w ").append(p.clkScaling ? 1 : 0).append(' ').append(HardwareConstants.EMMC_CLK_SCALING).append('\n');

        // 9. Charging control (clamped 300..2000 mA)
        int chg = p.chargingEnabled ? 1 : 0;
        sb.append("w ").append(chg).append(' ').append(HardwareConstants.BAT_CHARGING_EN).append('\n');
        sb.append("w ").append(chg).append(' ').append(HardwareConstants.BAT_CHARGING_EN2).append('\n');
        sb.append("w ").append(usbUa).append(' ').append(HardwareConstants.USB_CURRENT_MAX).append('\n');
        sb.append("w ").append(usbUa).append(' ').append(HardwareConstants.USB_INPUT_CURRENT_MAX).append('\n');

        return sb.toString();
    }

    public static ShellResult applyProfile(TunerProfile profile) {
        return runSu(buildApplyScript(profile));
    }

    public static boolean isBootScriptInstalled() {
        ShellResult res = runSu("[ -f " + HardwareConstants.BOOT_SCRIPT_PATH + " ] && echo YES || echo NO");
        return res.isOk() && res.output.trim().equals("YES");
    }

    public static ShellResult installBootScript(TunerProfile profile) {
        String inner = buildApplyScript(profile);
        // Non-blocking subshell waiting for sys.boot_completed=1 + 20s (runs after kenzo_tune.sh)
        String script = "#!/system/bin/sh\n"
                + "# Generated by Tuner (com.kenzo.tuner) - profile: " + safeName(profile.name) + "\n"
                + "(\n"
                + "  while [ \"$(getprop sys.boot_completed)\" != \"1\" ]; do sleep 2; done\n"
                + "  sleep 20\n"
                + inner
                + ") &\n";

        // Ensure strict Unix LF (\n)
        String lfScript = script.replace("\r\n", "\n").replace("\r", "\n");
        String cmd = "mkdir -p /data/adb/service.d\n"
                + "cat <<'TUNER_EOF' > " + HardwareConstants.BOOT_SCRIPT_PATH + "\n"
                + lfScript
                + "TUNER_EOF\n"
                + "chmod 755 " + HardwareConstants.BOOT_SCRIPT_PATH + "\n";
        return runSu(cmd);
    }

    public static ShellResult removeBootScript() {
        return runSu("rm -f " + HardwareConstants.BOOT_SCRIPT_PATH);
    }

    private static String safeName(String s) {
        if (s == null) return "Custom";
        return s.replaceAll("[^A-Za-z0-9 _/\\-.]", "");
    }

    private static long parseLong(String s) {
        try {
            return Long.parseLong(s.trim());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private static String parseActiveBracket(String s) {
        int a = s.indexOf('[');
        int b = s.indexOf(']');
        if (a >= 0 && b > a + 1) return s.substring(a + 1, b).trim();
        String[] parts = s.trim().split("\\s+");
        return parts.length > 0 ? parts[0] : "";
    }
}
