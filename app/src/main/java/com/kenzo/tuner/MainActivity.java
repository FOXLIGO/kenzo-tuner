package com.kenzo.tuner;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Pure OLED black, zero-bloat, 100% offline root hardware tuner for Redmi Note 3 (kenzo).
 */
public final class MainActivity extends Activity {

    // Palette
    private static final int COL_BG = 0xFF000000;
    private static final int COL_CARD = 0xFF14181A;
    private static final int COL_CARD_ACTIVE = 0xFF132422;
    private static final int COL_BORDER = 0xFF242B2F;
    private static final int COL_CHIP = 0xFF1C2226;
    private static final int COL_ACCENT = 0xFF5EE6D4;
    private static final int COL_ACCENT_SOFT = 0x265EE6D4;
    private static final int COL_TEXT = 0xFFF2F6F7;
    private static final int COL_SUB = 0xFF8E9BA2;
    private static final int COL_MUTED = 0xFF5B666C;
    private static final int COL_DANGER = 0xFFFF6B6B;
    private static final int COL_WARN = 0xFFFFC857;

    private static final long TELEMETRY_INTERVAL_MS = 2000L;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler uiHandler = new Handler(Looper.getMainLooper());

    private ProfileStore store;
    private TunerProfile draft = new TunerProfile();
    private boolean bindingControls = false;
    private boolean isResumed = false;
    private boolean rootOk = false;

    // Header & status views
    private TextView tvRootPill;
    private TextView tvBootPill;
    private TextView tvLiveCpu;
    private TextView tvLiveGpu;
    private TextView tvLiveRam;
    private TextView tvLiveBat;
    private TextView tvBatDetail;
    private TextView tvFooterStatus;
    private LinearLayout profilesContainer;

    // CPU controls
    private Spinner spLittleMin, spLittleMax, spBigMin, spBigMax;
    private final TextView[] coreChips = new TextView[6];
    private Switch swTouchboost;

    // GPU controls
    private Spinner spGpuMin, spGpuMax, spGpuGov, spAdrenoboost;

    // RAM / Bus controls
    private Spinner spBwMin, spBwMax, spBwGov, spCciMin, spCciMax, spCciGov;

    // Storage controls
    private Spinner spScheduler, spReadAhead;
    private Switch swClkScaling, swIostats;

    // Charging controls
    private Switch swCharging;
    private final TextView[] usbChips = new TextView[HardwareConstants.USB_CURRENT_PRESETS_MA.length];

    private final Runnable telemetryTick = new Runnable() {
        @Override
        public void run() {
            if (!isResumed) return;
            pollTelemetry(false);
            uiHandler.postDelayed(this, TELEMETRY_INTERVAL_MS);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new ProfileStore(this);
        draft = store.getActiveOrFirst().copy(
                store.getActiveOrFirst().id,
                store.getActiveOrFirst().name,
                store.getActiveOrFirst().builtIn
        );

        buildUi();
        renderProfilesList();
        bindDraftToControls();
        updateBootPill(store.isApplyOnBoot());
        checkRootAndBootState();
    }

    @Override
    protected void onResume() {
        super.onResume();
        isResumed = true;
        uiHandler.removeCallbacks(telemetryTick);
        uiHandler.post(telemetryTick);
    }

    @Override
    protected void onPause() {
        isResumed = false;
        uiHandler.removeCallbacks(telemetryTick);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        uiHandler.removeCallbacks(telemetryTick);
        executor.shutdownNow();
        super.onDestroy();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(COL_BG);
        root.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // ── Top Bar ────────────────────────────────────────────────────────
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(16), dp(14), dp(16), dp(10));

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvTitle = text("TUNER", 20, COL_TEXT, true);
        tvTitle.setLetterSpacing(0.12f);
        titleCol.addView(tvTitle);

        String ver = getVersionLabel();
        titleCol.addView(text("kenzo · v" + ver + " · offline", 11, COL_MUTED, false));
        topBar.addView(titleCol);

        tvBootPill = makePill("BOOT OFF", COL_MUTED, COL_CHIP, COL_BORDER);
        tvBootPill.setOnClickListener(v -> toggleBootScript());
        topBar.addView(tvBootPill);

        topBar.addView(hSpace(8));

        tvRootPill = makePill("ROOT...", COL_WARN, COL_CHIP, COL_BORDER);
        tvRootPill.setOnClickListener(v -> checkRootAndBootState());
        topBar.addView(tvRootPill);

        root.addView(topBar);

        // ── Top Live Status Strip ──────────────────────────────────────────
        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setBackground(roundBg(COL_CARD, COL_BORDER, 12, 1));
        strip.setPadding(dp(8), dp(10), dp(8), dp(10));
        LinearLayout.LayoutParams stripLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stripLp.setMargins(dp(12), 0, dp(12), dp(10));
        strip.setLayoutParams(stripLp);

        tvLiveCpu = addStatCell(strip, "CPU", "-- / -- MHz\n--/6 cores");
        tvLiveGpu = addStatCell(strip, "GPU", "-- MHz\nAdreno 510");
        tvLiveRam = addStatCell(strip, "RAM BW", "-- MB/s\nCCI --");
        tvLiveBat = addStatCell(strip, "BATTERY", "--%\n-- mA · --°C");
        root.addView(strip);

        // ── Scrollable Body ────────────────────────────────────────────────
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(12), 0, dp(12), dp(18));
        scroll.addView(body);

        // Profiles Card
        body.addView(buildProfilesCard());
        body.addView(vSpace(12));

        // Manual Fine-Tune Cards
        body.addView(buildCpuCard());
        body.addView(vSpace(12));
        body.addView(buildGpuCard());
        body.addView(vSpace(12));
        body.addView(buildRamCard());
        body.addView(vSpace(12));
        body.addView(buildStorageCard());
        body.addView(vSpace(12));
        body.addView(buildChargingCard());

        root.addView(scroll);

        // ── Bottom Action Bar ──────────────────────────────────────────────
        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.VERTICAL);
        footer.setBackgroundColor(COL_CARD);
        footer.setPadding(dp(14), dp(8), dp(14), dp(10));

        View divider = new View(this);
        divider.setBackgroundColor(COL_BORDER);
        root.addView(divider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        tvFooterStatus = text("Ready · local sysfs only", 11, COL_SUB, false);
        tvFooterStatus.setPadding(0, 0, 0, dp(6));
        tvFooterStatus.setSingleLine(true);
        tvFooterStatus.setEllipsize(TextUtils.TruncateAt.END);
        footer.addView(tvFooterStatus);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);

        Button btnRead = makeActionButton("READ LIVE", COL_CHIP, COL_TEXT, COL_BORDER);
        btnRead.setLayoutParams(new LinearLayout.LayoutParams(0, dp(42), 1f));
        btnRead.setOnClickListener(v -> pollTelemetry(true));
        btnRow.addView(btnRead);

        btnRow.addView(hSpace(10));

        Button btnApply = makeActionButton("APPLY CURRENT", COL_ACCENT, 0xFF001412, COL_ACCENT);
        btnApply.setLayoutParams(new LinearLayout.LayoutParams(0, dp(42), 1.4f));
        btnApply.setOnClickListener(v -> applyDraft(null));
        btnRow.addView(btnApply);

        footer.addView(btnRow);
        root.addView(footer);

        setContentView(root);
    }

    // ── Cards ──────────────────────────────────────────────────────────────

    private LinearLayout buildProfilesCard() {
        LinearLayout card = makeCard();
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, dp(10));

        TextView tvH = text("PROFILES", 12, COL_ACCENT, true);
        tvH.setLetterSpacing(0.10f);
        tvH.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(tvH);

        TextView btnReset = makeSmallBtn("Reset Defaults", COL_SUB);
        btnReset.setOnClickListener(v -> confirmResetDefaults());
        header.addView(btnReset);

        header.addView(hSpace(6));

        TextView btnNew = makeSmallBtn("+ New", COL_ACCENT);
        btnNew.setOnClickListener(v -> showNewOrEditProfileDialog(null));
        header.addView(btnNew);

        card.addView(header);

        profilesContainer = new LinearLayout(this);
        profilesContainer.setOrientation(LinearLayout.VERTICAL);
        card.addView(profilesContainer);
        return card;
    }

    private LinearLayout buildCpuCard() {
        LinearLayout card = makeCard();
        card.addView(cardHeader("CPU · HEXA-CORE (4×A53 + 2×A72)"));

        card.addView(subLabel("Little Cluster (cpu0–3)"));
        LinearLayout lRow = new LinearLayout(this);
        lRow.setOrientation(LinearLayout.HORIZONTAL);
        spLittleMin = makeFreqSpinner(HardwareConstants.LITTLE_FREQS_KHZ, true, " MHz");
        spLittleMax = makeFreqSpinner(HardwareConstants.LITTLE_FREQS_KHZ, true, " MHz");
        addLabeledSpinner(lRow, "Min", spLittleMin);
        lRow.addView(hSpace(10));
        addLabeledSpinner(lRow, "Max", spLittleMax);
        card.addView(lRow);

        card.addView(vSpace(8));
        card.addView(subLabel("Big Cluster (cpu4–5)"));
        LinearLayout bRow = new LinearLayout(this);
        bRow.setOrientation(LinearLayout.HORIZONTAL);
        spBigMin = makeFreqSpinner(HardwareConstants.BIG_FREQS_KHZ, true, " MHz");
        spBigMax = makeFreqSpinner(HardwareConstants.BIG_FREQS_KHZ, true, " MHz");
        addLabeledSpinner(bRow, "Min", spBigMin);
        bRow.addView(hSpace(10));
        addLabeledSpinner(bRow, "Max", spBigMax);
        card.addView(bRow);

        wireMinMaxPair(spLittleMin, spLittleMax, HardwareConstants.LITTLE_FREQS_KHZ,
                (min, max) -> { draft.littleMinKhz = min; draft.littleMaxKhz = max; });
        wireMinMaxPair(spBigMin, spBigMax, HardwareConstants.BIG_FREQS_KHZ,
                (min, max) -> { draft.bigMinKhz = min; draft.bigMaxKhz = max; });

        card.addView(vSpace(10));
        card.addView(subLabel("Online Cores (cpu0 locked ON)"));
        LinearLayout coreRow = new LinearLayout(this);
        coreRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < 6; i++) {
            final int idx = i;
            TextView chip = new TextView(this);
            chip.setText("C" + i);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            chip.setTypeface(Typeface.DEFAULT_BOLD);
            chip.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(36), 1f);
            if (i < 5) lp.setMargins(0, 0, dp(6), 0);
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> {
                if (idx == 0) {
                    toast("cpu0 must stay online");
                    return;
                }
                draft.coresOnline[idx] = !draft.coresOnline[idx];
                refreshCoreChips();
            });
            coreChips[i] = chip;
            coreRow.addView(chip);
        }
        card.addView(coreRow);

        card.addView(vSpace(8));
        swTouchboost = addSwitchRow(card, "Touchboost", "msm_performance touchboost", (b) -> draft.touchboost = b);
        return card;
    }

    private LinearLayout buildGpuCard() {
        LinearLayout card = makeCard();
        card.addView(cardHeader("GPU · ADRENO 510"));

        LinearLayout fRow = new LinearLayout(this);
        fRow.setOrientation(LinearLayout.HORIZONTAL);
        spGpuMin = makeFreqSpinner(HardwareConstants.GPU_FREQS_HZ, false, " MHz");
        spGpuMax = makeFreqSpinner(HardwareConstants.GPU_FREQS_HZ, false, " MHz");
        addLabeledSpinner(fRow, "Min", spGpuMin);
        fRow.addView(hSpace(10));
        addLabeledSpinner(fRow, "Max", spGpuMax);
        card.addView(fRow);

        wireMinMaxPair(spGpuMin, spGpuMax, HardwareConstants.GPU_FREQS_HZ,
                (min, max) -> { draft.gpuMinHz = min; draft.gpuMaxHz = max; });

        card.addView(vSpace(8));
        LinearLayout gRow = new LinearLayout(this);
        gRow.setOrientation(LinearLayout.HORIZONTAL);
        spGpuGov = makeStringSpinner(HardwareConstants.GPU_GOVERNORS);
        spAdrenoboost = makeStringSpinner(HardwareConstants.ADRENOBOOST_LABELS);
        addLabeledSpinner(gRow, "Governor", spGpuGov);
        gRow.addView(hSpace(10));
        addLabeledSpinner(gRow, "Adrenoboost", spAdrenoboost);
        card.addView(gRow);

        spGpuGov.setOnItemSelectedListener(simpleListener(pos -> {
            if (!bindingControls) draft.gpuGovernor = HardwareConstants.GPU_GOVERNORS[pos];
        }));
        spAdrenoboost.setOnItemSelectedListener(simpleListener(pos -> {
            if (!bindingControls) draft.adrenoboost = pos;
        }));
        return card;
    }

    private LinearLayout buildRamCard() {
        LinearLayout card = makeCard();
        card.addView(cardHeader("RAM / DDR BUS · LPDDR3"));

        card.addView(subLabel("cpubw Bandwidth (MB/s)"));
        LinearLayout bwRow = new LinearLayout(this);
        bwRow.setOrientation(LinearLayout.HORIZONTAL);
        spBwMin = makeRawSpinner(HardwareConstants.CPUBW_FREQS_MBS, " MB/s");
        spBwMax = makeRawSpinner(HardwareConstants.CPUBW_FREQS_MBS, " MB/s");
        addLabeledSpinner(bwRow, "Min", spBwMin);
        bwRow.addView(hSpace(10));
        addLabeledSpinner(bwRow, "Max", spBwMax);
        card.addView(bwRow);
        spBwGov = makeStringSpinner(HardwareConstants.BUS_GOVERNORS);
        card.addView(vSpace(6));
        addSingleLabeledSpinner(card, "cpubw Governor", spBwGov);

        wireMinMaxPair(spBwMin, spBwMax, HardwareConstants.CPUBW_FREQS_MBS,
                (min, max) -> { draft.cpubwMin = min; draft.cpubwMax = max; });
        spBwGov.setOnItemSelectedListener(simpleListener(pos -> {
            if (!bindingControls) draft.cpubwGovernor = HardwareConstants.BUS_GOVERNORS[pos];
        }));

        card.addView(vSpace(10));
        card.addView(subLabel("qcom,cci.48 Interconnect"));
        LinearLayout cciRow = new LinearLayout(this);
        cciRow.setOrientation(LinearLayout.HORIZONTAL);
        spCciMin = makeFreqSpinner(HardwareConstants.CCI_FREQS_KHZ, true, " MHz");
        spCciMax = makeFreqSpinner(HardwareConstants.CCI_FREQS_KHZ, true, " MHz");
        addLabeledSpinner(cciRow, "Min", spCciMin);
        cciRow.addView(hSpace(10));
        addLabeledSpinner(cciRow, "Max", spCciMax);
        card.addView(cciRow);
        spCciGov = makeStringSpinner(HardwareConstants.BUS_GOVERNORS);
        card.addView(vSpace(6));
        addSingleLabeledSpinner(card, "CCI Governor", spCciGov);

        wireMinMaxPair(spCciMin, spCciMax, HardwareConstants.CCI_FREQS_KHZ,
                (min, max) -> { draft.cciMinKhz = min; draft.cciMaxKhz = max; });
        spCciGov.setOnItemSelectedListener(simpleListener(pos -> {
            if (!bindingControls) draft.cciGovernor = HardwareConstants.BUS_GOVERNORS[pos];
        }));
        return card;
    }

    private LinearLayout buildStorageCard() {
        LinearLayout card = makeCard();
        card.addView(cardHeader("STORAGE · eMMC 5.1"));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        spScheduler = makeStringSpinner(HardwareConstants.IO_SCHEDULERS);
        String[] raLabels = new String[HardwareConstants.READ_AHEAD_OPTIONS.length];
        for (int i = 0; i < raLabels.length; i++) {
            raLabels[i] = HardwareConstants.READ_AHEAD_OPTIONS[i] + " KB";
        }
        spReadAhead = makeStringSpinner(raLabels);
        addLabeledSpinner(row, "I/O Scheduler", spScheduler);
        row.addView(hSpace(10));
        addLabeledSpinner(row, "Read-Ahead", spReadAhead);
        card.addView(row);

        spScheduler.setOnItemSelectedListener(simpleListener(pos -> {
            if (!bindingControls) draft.ioScheduler = HardwareConstants.IO_SCHEDULERS[pos];
        }));
        spReadAhead.setOnItemSelectedListener(simpleListener(pos -> {
            if (!bindingControls) draft.readAheadKb = HardwareConstants.READ_AHEAD_OPTIONS[pos];
        }));

        card.addView(vSpace(8));
        swClkScaling = addSwitchRow(card, "eMMC Clock Scaling", "Save idle power", b -> draft.clkScaling = b);
        swIostats = addSwitchRow(card, "I/O Stats", "Kernel queue accounting", b -> draft.iostats = b);
        return card;
    }

    private LinearLayout buildChargingCard() {
        LinearLayout card = makeCard();
        card.addView(cardHeader("CHARGING · PMI8952"));

        tvBatDetail = text("Waiting for battery telemetry...", 12, COL_SUB, false);
        tvBatDetail.setPadding(0, 0, 0, dp(8));
        card.addView(tvBatDetail);

        swCharging = addSwitchRow(card, "Charging Enabled", "battery/charging_enabled", b -> draft.chargingEnabled = b);

        card.addView(vSpace(6));
        card.addView(subLabel("USB Current Limit (clamped 300–2000 mA)"));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < HardwareConstants.USB_CURRENT_PRESETS_MA.length; i++) {
            final int ma = HardwareConstants.USB_CURRENT_PRESETS_MA[i];
            TextView chip = new TextView(this);
            chip.setText(String.valueOf(ma));
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            chip.setTypeface(Typeface.DEFAULT_BOLD);
            chip.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(34), 1f);
            if (i < HardwareConstants.USB_CURRENT_PRESETS_MA.length - 1) lp.setMargins(0, 0, dp(6), 0);
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> {
                draft.usbCurrentMaxMa = ma;
                refreshUsbChips();
            });
            usbChips[i] = chip;
            row.addView(chip);
        }
        card.addView(row);
        return card;
    }

    // ── Profiles Rendering & Dialogs ───────────────────────────────────────

    private void renderProfilesList() {
        profilesContainer.removeAllViews();
        List<TunerProfile> list = store.getProfiles();
        String activeId = store.getActiveProfileId();

        for (int i = 0; i < list.size(); i++) {
            final TunerProfile p = list.get(i);
            boolean active = p.id.equals(activeId);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(roundBg(active ? COL_CARD_ACTIVE : COL_CHIP,
                    active ? COL_ACCENT : COL_BORDER, 10, 1));
            row.setPadding(dp(12), dp(10), dp(10), dp(10));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i < list.size() - 1) lp.setMargins(0, 0, 0, dp(8));
            row.setLayoutParams(lp);

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            LinearLayout nameRow = new LinearLayout(this);
            nameRow.setOrientation(LinearLayout.HORIZONTAL);
            nameRow.setGravity(Gravity.CENTER_VERTICAL);
            nameRow.addView(text(p.name, 14, active ? COL_ACCENT : COL_TEXT, true));
            if (p.builtIn) {
                TextView tag = text("  BUILT-IN", 9, COL_MUTED, true);
                nameRow.addView(tag);
            }
            info.addView(nameRow);
            info.addView(text(p.summaryLine(), 11, COL_SUB, false));
            row.addView(info);

            TextView btnEdit = makeSmallBtn("Edit", COL_SUB);
            btnEdit.setOnClickListener(v -> showProfileMenu(p));
            row.addView(btnEdit);

            row.setOnClickListener(v -> {
                draft = p.copy(p.id, p.name, p.builtIn);
                store.setActiveProfileId(p.id);
                bindDraftToControls();
                renderProfilesList();
                applyDraft(p.name);
            });

            profilesContainer.addView(row);
        }
    }

    private void showProfileMenu(final TunerProfile p) {
        String[] options = p.builtIn
                ? new String[]{"Load into Controls", "Save Current Controls to Profile", "Rename"}
                : new String[]{"Load into Controls", "Save Current Controls to Profile", "Rename", "Delete Profile"};

        new AlertDialog.Builder(this, R.style.Theme_Tuner_Dialog)
                .setTitle(p.name)
                .setItems(options, (d, which) -> {
                    if (which == 0) {
                        draft = p.copy(p.id, p.name, p.builtIn);
                        store.setActiveProfileId(p.id);
                        bindDraftToControls();
                        renderProfilesList();
                        setStatus("Loaded " + p.name + " into controls");
                    } else if (which == 1) {
                        TunerProfile updated = draft.copy(p.id, p.name, p.builtIn);
                        store.addOrUpdate(updated);
                        renderProfilesList();
                        setStatus("Saved current settings to " + p.name);
                    } else if (which == 2) {
                        showNewOrEditProfileDialog(p);
                    } else if (which == 3 && !p.builtIn) {
                        store.deleteCustom(p.id);
                        renderProfilesList();
                        setStatus("Deleted " + p.name);
                    }
                })
                .show();
    }

    private void showNewOrEditProfileDialog(final TunerProfile existing) {
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        input.setHint("Profile name");
        input.setTextColor(COL_TEXT);
        input.setHintTextColor(COL_MUTED);
        input.setText(existing == null ? "" : existing.name);
        input.setPadding(dp(18), dp(14), dp(18), dp(14));

        new AlertDialog.Builder(this, R.style.Theme_Tuner_Dialog)
                .setTitle(existing == null ? "New Custom Profile" : "Rename Profile")
                .setMessage(existing == null ? "Saves current manual controls as a new profile." : null)
                .setView(input)
                .setPositiveButton("Save", (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) {
                        toast("Enter a profile name");
                        return;
                    }
                    if (existing == null) {
                        TunerProfile created = draft.copy("custom_" + System.currentTimeMillis(), name, false);
                        store.addOrUpdate(created);
                        store.setActiveProfileId(created.id);
                        renderProfilesList();
                        setStatus("Created profile: " + name);
                    } else {
                        existing.name = name;
                        store.addOrUpdate(existing);
                        renderProfilesList();
                        setStatus("Renamed to " + name);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void confirmResetDefaults() {
        new AlertDialog.Builder(this, R.style.Theme_Tuner_Dialog)
                .setTitle("Reset Built-in Defaults?")
                .setMessage("Restores Ultra Idle, Media / YT, Balanced, and Gaming Max to factory values. Custom profiles are kept.")
                .setPositiveButton("Reset", (d, w) -> {
                    store.resetBuiltInDefaults();
                    TunerProfile active = store.getActiveOrFirst();
                    draft = active.copy(active.id, active.name, active.builtIn);
                    bindDraftToControls();
                    renderProfilesList();
                    setStatus("Built-in profiles reset to defaults");
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ── Root / Telemetry / Apply / Boot Script ─────────────────────────────

    private void checkRootAndBootState() {
        executor.execute(() -> {
            final String ver = SysfsEngine.checkRootVersion();
            final boolean bootExists = ver != null && SysfsEngine.isBootScriptInstalled();
            uiHandler.post(() -> {
                rootOk = ver != null;
                if (rootOk) {
                    tvRootPill.setText("ROOT");
                    tvRootPill.setTextColor(COL_ACCENT);
                    tvRootPill.setBackground(roundBg(COL_ACCENT_SOFT, COL_ACCENT, 20, 1));
                    setStatus("Root ready: " + ver);
                } else {
                    tvRootPill.setText("NO ROOT");
                    tvRootPill.setTextColor(COL_DANGER);
                    tvRootPill.setBackground(roundBg(0x26FF6B6B, COL_DANGER, 20, 1));
                    setStatus("Root denied — grant su in SukiSU-Nova");
                }
                store.setApplyOnBoot(bootExists);
                updateBootPill(bootExists);
            });
        });
    }

    private void pollTelemetry(final boolean loadIntoControls) {
        executor.execute(() -> {
            final SysfsEngine.Telemetry t = SysfsEngine.readTelemetry();
            uiHandler.post(() -> {
                if (!t.valid) return;
                if (!rootOk) {
                    rootOk = true;
                    tvRootPill.setText("ROOT");
                    tvRootPill.setTextColor(COL_ACCENT);
                    tvRootPill.setBackground(roundBg(COL_ACCENT_SOFT, COL_ACCENT, 20, 1));
                }
                tvLiveCpu.setText(HardwareConstants.fmtMhzFromKhz(t.cpu0CurKhz)
                        + " / " + HardwareConstants.fmtMhzFromKhz(t.cpu4CurKhz) + "\n"
                        + t.activeCores() + "/6 cores");
                tvLiveGpu.setText(HardwareConstants.fmtMhzFromHz(t.gpuCurHz) + " MHz\n"
                        + (t.gpuGov.isEmpty() ? "Adreno 510" : t.gpuGov));
                tvLiveRam.setText(t.cpubwCur + " MB/s\nCCI "
                        + HardwareConstants.fmtMhzFromKhz(t.cciCurKhz));
                tvLiveBat.setText(t.batCapacity + "% · " + t.batCurrentMa + "mA\n"
                        + t.batVoltageMv + "mV · " + String.format("%.1f°C", t.batTempC));
                tvBatDetail.setText(t.batCapacity + "% · " + t.batCurrentMa + " mA · "
                        + t.batVoltageMv + " mV · " + String.format("%.1f°C", t.batTempC)
                        + " · " + t.batStatus + " (" + t.batHealth + ")");

                if (loadIntoControls) {
                    draft = t.toProfile(draft.id, draft.name);
                    bindDraftToControls();
                    setStatus("Loaded live hardware state");
                }
            });
        });
    }

    private void applyDraft(final String label) {
        draft.enforceConstraints();
        final TunerProfile toApply = draft.copy(draft.id, draft.name, draft.builtIn);
        final String display = label != null ? label : "current settings";
        setStatus("Applying " + display + "...");
        executor.execute(() -> {
            final SysfsEngine.ShellResult res = SysfsEngine.applyProfile(toApply);
            final boolean updateBoot = store.isApplyOnBoot();
            if (res.isOk() && updateBoot) {
                SysfsEngine.installBootScript(toApply);
            }
            uiHandler.post(() -> {
                if (res.isOk()) {
                    setStatus("Applied " + display + " in " + res.elapsedMs + " ms"
                            + (updateBoot ? " · boot updated" : ""));
                    pollTelemetry(false);
                } else {
                    setStatus("Apply failed (exit " + res.exitCode + ")");
                    toast("Root apply failed");
                }
            });
        });
    }

    private void toggleBootScript() {
        final boolean enable = !store.isApplyOnBoot();
        final TunerProfile snap = draft.copy(draft.id, draft.name, draft.builtIn);
        executor.execute(() -> {
            final SysfsEngine.ShellResult res = enable
                    ? SysfsEngine.installBootScript(snap)
                    : SysfsEngine.removeBootScript();
            uiHandler.post(() -> {
                if (res.isOk()) {
                    store.setApplyOnBoot(enable);
                    updateBootPill(enable);
                    setStatus(enable
                            ? "Boot script written: " + HardwareConstants.BOOT_SCRIPT_PATH
                            : "Boot script removed");
                } else {
                    toast("Failed to update boot script");
                }
            });
        });
    }

    private void updateBootPill(boolean on) {
        if (on) {
            tvBootPill.setText("BOOT ON");
            tvBootPill.setTextColor(COL_ACCENT);
            tvBootPill.setBackground(roundBg(COL_ACCENT_SOFT, COL_ACCENT, 20, 1));
        } else {
            tvBootPill.setText("BOOT OFF");
            tvBootPill.setTextColor(COL_MUTED);
            tvBootPill.setBackground(roundBg(COL_CHIP, COL_BORDER, 20, 1));
        }
    }

    // ── Binding ────────────────────────────────────────────────────────────

    private void bindDraftToControls() {
        draft.enforceConstraints();
        bindingControls = true;
        try {
            spLittleMin.setSelection(HardwareConstants.indexOf(draft.littleMinKhz, HardwareConstants.LITTLE_FREQS_KHZ));
            spLittleMax.setSelection(HardwareConstants.indexOf(draft.littleMaxKhz, HardwareConstants.LITTLE_FREQS_KHZ));
            spBigMin.setSelection(HardwareConstants.indexOf(draft.bigMinKhz, HardwareConstants.BIG_FREQS_KHZ));
            spBigMax.setSelection(HardwareConstants.indexOf(draft.bigMaxKhz, HardwareConstants.BIG_FREQS_KHZ));
            swTouchboost.setChecked(draft.touchboost);
            refreshCoreChips();

            spGpuMin.setSelection(HardwareConstants.indexOf(draft.gpuMinHz, HardwareConstants.GPU_FREQS_HZ));
            spGpuMax.setSelection(HardwareConstants.indexOf(draft.gpuMaxHz, HardwareConstants.GPU_FREQS_HZ));
            spGpuGov.setSelection(HardwareConstants.indexOf(draft.gpuGovernor, HardwareConstants.GPU_GOVERNORS));
            spAdrenoboost.setSelection(draft.adrenoboost);

            spBwMin.setSelection(HardwareConstants.indexOf(draft.cpubwMin, HardwareConstants.CPUBW_FREQS_MBS));
            spBwMax.setSelection(HardwareConstants.indexOf(draft.cpubwMax, HardwareConstants.CPUBW_FREQS_MBS));
            spBwGov.setSelection(HardwareConstants.indexOf(draft.cpubwGovernor, HardwareConstants.BUS_GOVERNORS));
            spCciMin.setSelection(HardwareConstants.indexOf(draft.cciMinKhz, HardwareConstants.CCI_FREQS_KHZ));
            spCciMax.setSelection(HardwareConstants.indexOf(draft.cciMaxKhz, HardwareConstants.CCI_FREQS_KHZ));
            spCciGov.setSelection(HardwareConstants.indexOf(draft.cciGovernor, HardwareConstants.BUS_GOVERNORS));

            spScheduler.setSelection(HardwareConstants.indexOf(draft.ioScheduler, HardwareConstants.IO_SCHEDULERS));
            spReadAhead.setSelection(HardwareConstants.indexOf(draft.readAheadKb, HardwareConstants.READ_AHEAD_OPTIONS));
            swClkScaling.setChecked(draft.clkScaling);
            swIostats.setChecked(draft.iostats);

            swCharging.setChecked(draft.chargingEnabled);
            refreshUsbChips();
        } finally {
            bindingControls = false;
        }
    }

    private void refreshCoreChips() {
        for (int i = 0; i < 6; i++) {
            boolean on = i == 0 || draft.coresOnline[i];
            coreChips[i].setTextColor(on ? (i == 0 ? COL_TEXT : COL_ACCENT) : COL_MUTED);
            coreChips[i].setBackground(roundBg(on ? COL_ACCENT_SOFT : COL_CHIP,
                    on ? COL_ACCENT : COL_BORDER, 8, 1));
        }
    }

    private void refreshUsbChips() {
        int nearest = HardwareConstants.USB_CURRENT_PRESETS_MA[
                HardwareConstants.indexOf(draft.usbCurrentMaxMa, HardwareConstants.USB_CURRENT_PRESETS_MA)];
        for (int i = 0; i < HardwareConstants.USB_CURRENT_PRESETS_MA.length; i++) {
            boolean active = HardwareConstants.USB_CURRENT_PRESETS_MA[i] == nearest;
            usbChips[i].setTextColor(active ? COL_ACCENT : COL_SUB);
            usbChips[i].setBackground(roundBg(active ? COL_ACCENT_SOFT : COL_CHIP,
                    active ? COL_ACCENT : COL_BORDER, 8, 1));
        }
    }

    // ── Helper Builders ────────────────────────────────────────────────────

    private interface MinMaxCallback {
        void onChanged(long min, long max);
    }

    private interface PosCallback {
        void onSelected(int pos);
    }

    private interface BoolCallback {
        void onChanged(boolean value);
    }

    private void wireMinMaxPair(final Spinner spMin, final Spinner spMax,
                                final long[] table, final MinMaxCallback cb) {
        spMin.setOnItemSelectedListener(simpleListener(pos -> {
            if (bindingControls) return;
            int maxPos = spMax.getSelectedItemPosition();
            if (pos > maxPos) {
                bindingControls = true;
                spMax.setSelection(pos);
                maxPos = pos;
                bindingControls = false;
            }
            cb.onChanged(table[pos], table[maxPos]);
        }));
        spMax.setOnItemSelectedListener(simpleListener(pos -> {
            if (bindingControls) return;
            int minPos = spMin.getSelectedItemPosition();
            if (pos < minPos) {
                bindingControls = true;
                spMin.setSelection(pos);
                minPos = pos;
                bindingControls = false;
            }
            cb.onChanged(table[minPos], table[pos]);
        }));
    }

    private AdapterView.OnItemSelectedListener simpleListener(final PosCallback cb) {
        return new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                cb.onSelected(pos);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        };
    }

    private Spinner makeFreqSpinner(long[] values, boolean isKhz, String suffix) {
        String[] labels = new String[values.length];
        for (int i = 0; i < values.length; i++) {
            labels[i] = (isKhz ? HardwareConstants.fmtMhzFromKhz(values[i])
                    : HardwareConstants.fmtMhzFromHz(values[i])) + suffix;
        }
        return makeStringSpinner(labels);
    }

    private Spinner makeRawSpinner(long[] values, String suffix) {
        String[] labels = new String[values.length];
        for (int i = 0; i < values.length; i++) {
            labels[i] = values[i] + suffix;
        }
        return makeStringSpinner(labels);
    }

    private Spinner makeStringSpinner(String[] items) {
        Spinner sp = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, items) {
            @Override
            public View getView(int pos, View convertView, ViewGroup parent) {
                TextView tv = (TextView) super.getView(pos, convertView, parent);
                tv.setTextColor(COL_TEXT);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                tv.setPadding(dp(8), dp(6), dp(22), dp(6));
                return tv;
            }

            @Override
            public View getDropDownView(int pos, View convertView, ViewGroup parent) {
                TextView tv = (TextView) super.getDropDownView(pos, convertView, parent);
                tv.setTextColor(COL_TEXT);
                tv.setBackgroundColor(COL_CARD);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                tv.setPadding(dp(14), dp(10), dp(14), dp(10));
                return tv;
            }
        };
        sp.setAdapter(adapter);
        sp.setBackground(roundBg(COL_CHIP, COL_BORDER, 8, 1));
        sp.setPopupBackgroundDrawable(roundBg(COL_CARD, COL_BORDER, 8, 1));
        return sp;
    }

    private void addLabeledSpinner(LinearLayout row, String label, Spinner sp) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView tv = text(label, 10, COL_MUTED, true);
        tv.setPadding(dp(2), 0, 0, dp(3));
        col.addView(tv);
        sp.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38)));
        col.addView(sp);
        row.addView(col);
    }

    private void addSingleLabeledSpinner(LinearLayout parent, String label, Spinner sp) {
        TextView tv = text(label, 10, COL_MUTED, true);
        tv.setPadding(dp(2), 0, 0, dp(3));
        parent.addView(tv);
        sp.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38)));
        parent.addView(sp);
    }

    private Switch addSwitchRow(LinearLayout parent, String title, String sub, final BoolCallback cb) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(6), 0, dp(4));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(text(title, 13, COL_TEXT, false));
        col.addView(text(sub, 10, COL_MUTED, false));
        row.addView(col);

        Switch sw = new Switch(this);
        sw.setOnCheckedChangeListener((btn, checked) -> {
            if (!bindingControls) cb.onChanged(checked);
        });
        row.addView(sw);
        parent.addView(row);
        return sw;
    }

    private LinearLayout makeCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundBg(COL_CARD, COL_BORDER, 14, 1));
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        return card;
    }

    private TextView cardHeader(String title) {
        TextView tv = text(title, 11, COL_ACCENT, true);
        tv.setLetterSpacing(0.08f);
        tv.setPadding(0, 0, 0, dp(8));
        return tv;
    }

    private TextView subLabel(String label) {
        TextView tv = text(label, 11, COL_SUB, false);
        tv.setPadding(0, 0, 0, dp(4));
        return tv;
    }

    private TextView addStatCell(LinearLayout parent, String label, String initial) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER);
        cell.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView tvLabel = text(label, 9, COL_MUTED, true);
        tvLabel.setLetterSpacing(0.08f);
        cell.addView(tvLabel);
        TextView tvVal = text(initial, 10, COL_TEXT, false);
        tvVal.setGravity(Gravity.CENTER);
        tvVal.setTypeface(Typeface.MONOSPACE);
        tvVal.setPadding(0, dp(2), 0, 0);
        cell.addView(tvVal);
        parent.addView(cell);
        return tvVal;
    }

    private TextView makePill(String label, int textCol, int bgCol, int borderCol) {
        TextView tv = text(label, 10, textCol, true);
        tv.setBackground(roundBg(bgCol, borderCol, 20, 1));
        tv.setPadding(dp(10), dp(5), dp(10), dp(5));
        tv.setLetterSpacing(0.06f);
        return tv;
    }

    private TextView makeSmallBtn(String label, int color) {
        TextView tv = text(label, 11, color, true);
        tv.setBackground(roundBg(COL_CHIP, COL_BORDER, 8, 1));
        tv.setPadding(dp(10), dp(5), dp(10), dp(5));
        return tv;
    }

    private Button makeActionButton(String label, int bgCol, int textCol, int borderCol) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(textCol);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setAllCaps(true);
        b.setBackground(roundBg(bgCol, borderCol, 10, 1));
        return b;
    }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(s);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTextColor(color);
        if (bold) tv.setTypeface(Typeface.DEFAULT_BOLD);
        return tv;
    }

    private GradientDrawable roundBg(int fill, int stroke, int radiusDp, int strokeDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill);
        gd.setCornerRadius(dp(radiusDp));
        gd.setStroke(dp(strokeDp), stroke);
        return gd;
    }

    private View vSpace(int dpVal) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(dpVal)));
        return v;
    }

    private View hSpace(int dpVal) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(dpVal), 1));
        return v;
    }

    private int dp(int val) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, val, getResources().getDisplayMetrics()));
    }

    private void setStatus(String s) {
        if (tvFooterStatus != null) tvFooterStatus.setText(s);
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private String getVersionLabel() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            return pi.versionName == null ? "1.0.0" : pi.versionName;
        } catch (Exception e) {
            return "1.0.0";
        }
    }
}
