package com.soundup.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.soundup.app.ui.GlowSwitch;
import com.soundup.app.ui.LevelSelectorView;
import com.soundup.app.ui.VolumeDialView;
import com.soundup.app.ui.WaveformView;

public class MainActivity extends Activity {

    private static final int REQ_NOTIFICATIONS = 81;

    private SharedPreferences prefs;
    private SharedPreferences.OnSharedPreferenceChangeListener prefListener;

    private View onboardingRoot;
    private View dashboardRoot;
    private ScrollView dashboardScroll;

    private VolumeDialView dial;
    private LevelSelectorView levelSelector;
    private SeekBar boostSlider;
    private GlowSwitch boostSwitch;
    private TextView gainBadge;
    private TextView levelValue;
    private TextView statusText;
    private TextView bgSub;
    private TextView updateSub;
    private TextView updateVersion;
    private View statusPill;
    private View statusDot;
    private View bgDot;
    private WaveformView waveform;
    private View permCard;
    private View limitCard;
    private TextView limitText;
    private View aboutCard;
    private View aboutHeader;
    private View aboutBody;
    private ImageView aboutChevron;
    private View infoButton;

    private boolean dashboardShown;
    private boolean aboutExpanded;
    private boolean autoCheckScheduled;
    private int lastPercent = -1;
    private final Handler percentHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingPercent;
    private boolean lastEnabled = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.edgeToEdge(this);
        setContentView(R.layout.activity_main);

        View contentHost = findViewById(R.id.content_host);
        Ui.padWithInsets(contentHost);

        bindViews();
        prefs = Prefs.prefs(this);
        prefListener = (sharedPreferences, key) -> {
            if (Prefs.KEY_ENABLED.equals(key) || Prefs.KEY_PERCENT.equals(key)) {
                refreshUi(true);
            }
        };
        prefs.registerOnSharedPreferenceChangeListener(prefListener);

        setupListeners();
        setVersionFooter();
        applyGradientText();

        if (Prefs.isOnboarded(this)) {
            showDashboard(false);
            ensureServiceRunning();
        } else {
            showOnboarding();
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        refreshUi(false);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshUi(false);
    }

    @Override
    protected void onDestroy() {
        if (prefListener != null) {
            prefs.unregisterOnSharedPreferenceChangeListener(prefListener);
            prefListener = null;
        }
        super.onDestroy();
    }

    private void bindViews() {
        onboardingRoot = findViewById(R.id.onboarding_root);
        dashboardRoot = findViewById(R.id.dashboard_root);
        // The <include> id replaces the ScrollView root id, so reuse dashboardRoot.
        dashboardScroll = (ScrollView) dashboardRoot;

        dial = findViewById(R.id.dial);
        levelSelector = findViewById(R.id.level_selector);
        boostSlider = findViewById(R.id.boost_slider);
        boostSlider.setMax(100);
        boostSwitch = findViewById(R.id.boost_switch);
        gainBadge = findViewById(R.id.gain_badge);
        levelValue = findViewById(R.id.level_value);
        statusPill = findViewById(R.id.status_pill);
        statusDot = findViewById(R.id.status_dot);
        statusText = findViewById(R.id.status_text);
        bgDot = findViewById(R.id.bg_dot);
        bgSub = findViewById(R.id.bg_sub);
        updateSub = findViewById(R.id.update_sub);
        updateVersion = findViewById(R.id.update_version);
        waveform = findViewById(R.id.waveform);
        permCard = findViewById(R.id.perm_card);
        limitCard = findViewById(R.id.limit_card);
        limitText = findViewById(R.id.limit_text);
        aboutCard = findViewById(R.id.about_card);
        aboutHeader = findViewById(R.id.about_header);
        aboutBody = findViewById(R.id.about_body);
        aboutChevron = findViewById(R.id.about_chevron);
        infoButton = findViewById(R.id.info_btn);
    }

    private void setupListeners() {
        boostSwitch.setOnCheckedChangeListener(checked -> {
            if (checked) {
                if (Prefs.getPercent(this) == 0) {
                    Prefs.setPercent(this, Prefs.DEFAULT_PERCENT);
                }
                Prefs.setEnabled(this, true);
                ensureServiceRunning();
            } else {
                Prefs.setEnabled(this, false);
            }
            refreshUi(true);
        });

        levelSelector.setOnLevelSelectedListener(percent -> {
            Prefs.setPercent(this, percent);
            Prefs.setEnabled(this, percent > 0);
            if (percent > 0) {
                ensureServiceRunning();
            }
            refreshUi(true);
        });

        boostSlider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser) {
                    return;
                }
                previewPercent(progress);
                schedulePercentSave(progress);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                savePercent(seekBar.getProgress());
            }
        });

        findViewById(R.id.btn_notifications).setOnClickListener(v -> openNotificationSettings());
        findViewById(R.id.btn_perm).setOnClickListener(v -> requestNotificationPermission());
        findViewById(R.id.btn_quit).setOnClickListener(v -> confirmQuit());

        aboutHeader.setOnClickListener(v -> setAboutExpanded(!aboutExpanded, true));
        findViewById(R.id.update_row).setOnClickListener(v -> checkForUpdates(true));
        infoButton.setOnClickListener(v -> {
            if (!aboutExpanded) {
                setAboutExpanded(true, true);
            }
            dashboardScroll.post(() -> dashboardScroll.smoothScrollTo(0,
                    Math.max(0, aboutCard.getTop() - Ui.dp(this, 16))));
        });

        findViewById(R.id.onboard_cta).setOnClickListener(v -> activate());
        findViewById(R.id.onboard_skip).setOnClickListener(v -> skipOnboarding());
    }

    private void setVersionFooter() {
        TextView footer = findViewById(R.id.footer);
        try {
            PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            footer.setText(getString(R.string.dash_version, info.versionName));
            updateVersion.setText("v" + info.versionName);
        } catch (PackageManager.NameNotFoundException ignored) {
            footer.setText(getString(R.string.dash_version, "1.0.0"));
            updateVersion.setText("v1.0.0");
        }
    }

    private void applyGradientText() {
        TextView accent = findViewById(R.id.onboard_headline_accent);
        Ui.gradientText(accent, getColor(R.color.cyan), getColor(R.color.violet));
    }

    private void showOnboarding() {
        dashboardRoot.setVisibility(View.GONE);
        onboardingRoot.setVisibility(View.VISIBLE);
        onboardingRoot.setAlpha(1f);
        dashboardShown = false;
        animateOnboarding();
    }

    private void showDashboard(boolean animate) {
        dashboardShown = true;
        refreshUi(false);

        if (dashboardRoot.getVisibility() != View.VISIBLE) {
            dashboardRoot.setVisibility(View.VISIBLE);
            dashboardRoot.setAlpha(0f);
        }

        if (animate) {
            onboardingRoot.animate().alpha(0f).setDuration(220)
                    .withEndAction(() -> onboardingRoot.setVisibility(View.GONE))
                    .start();
            dashboardRoot.animate().alpha(1f).setDuration(360).start();
            animateDashboardChildren(90);
        } else {
            onboardingRoot.setVisibility(View.GONE);
            dashboardRoot.setAlpha(1f);
            animateDashboardChildren(0);
        }
        scheduleAutoUpdateCheck();
    }

    private void activate() {
        Prefs.setOnboarded(this, true);
        Prefs.setEnabled(this, true);
        if (Prefs.getPercent(this) == 0) {
            Prefs.setPercent(this, Prefs.DEFAULT_PERCENT);
        }
        ensureServiceRunning();
        showDashboard(true);
        if (!notificationsEnabled() && Build.VERSION.SDK_INT >= 33) {
            requestNotificationPermission();
        }
    }

    private void skipOnboarding() {
        Prefs.setOnboarded(this, true);
        Prefs.setEnabled(this, false);
        ensureServiceRunning();
        showDashboard(true);
    }

    private void ensureServiceRunning() {
        if (SoundUpService.isRunning()) {
            return;
        }
        startServiceCompat();
    }

    private void startServiceCompat() {
        try {
            Intent intent = new Intent(this, SoundUpService.class);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }
        } catch (Throwable ignored) {
            // Foreground restrictions; the user can try again from the UI.
        }
    }

    private void refreshServiceNotification() {
        try {
            Intent intent = new Intent(this, SoundUpService.class)
                    .setAction(SoundUpService.ACTION_REFRESH);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }
        } catch (Throwable ignored) {
        }
    }

    private boolean notificationsEnabled() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        NotificationManager nm = getSystemService(NotificationManager.class);
        return nm != null && nm.areNotificationsEnabled();
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            boolean granted = checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    == PackageManager.PERMISSION_GRANTED;
            if (!granted && !Prefs.hasAskedNotifications(this)) {
                Prefs.setAskedNotifications(this, true);
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
                        REQ_NOTIFICATIONS);
                return;
            }
        }
        openNotificationSettings();
    }

    private void openNotificationSettings() {
        Intent intent;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
        } else {
            intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.parse("package:" + getPackageName()));
        }
        try {
            startActivity(intent);
        } catch (Throwable ignored) {
            Toast.makeText(this, R.string.toast_notif_off, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_NOTIFICATIONS) {
            Prefs.setAskedNotifications(this, true);
            refreshUi(false);
            refreshServiceNotification();
        }
    }

    private void previewPercent(int percent) {
        int value = Prefs.clampPercent(percent);
        levelSelector.setPercent(value, false);
        dial.setPercent(value, false);
        boolean active = value > 0;
        if (lastEnabled != active) {
            dial.setBoostEnabled(active, false);
            lastEnabled = active;
        }
        if (boostSwitch.isChecked() != active) {
            boostSwitch.setChecked(active, false);
        }
        lastPercent = value;
        gainBadge.setText(Prefs.dbLabel(value));
        levelValue.setText(value + "%");
    }

    private void schedulePercentSave(int percent) {
        if (pendingPercent != null) {
            percentHandler.removeCallbacks(pendingPercent);
        }
        final int value = Prefs.clampPercent(percent);
        pendingPercent = () -> savePercent(value);
        percentHandler.postDelayed(pendingPercent, 150);
    }

    private void savePercent(int percent) {
        if (pendingPercent != null) {
            percentHandler.removeCallbacks(pendingPercent);
            pendingPercent = null;
        }
        int value = Prefs.clampPercent(percent);
        Prefs.setPercent(this, value);
        Prefs.setEnabled(this, value > 0);
        if (value > 0) {
            ensureServiceRunning();
        }
        refreshUi(false);
    }

    private void refreshUi(boolean animate) {
        boolean rawEnabled = Prefs.isEnabled(this);
        int percent = Prefs.getPercent(this);
        boolean active = rawEnabled && percent > 0;

        if (boostSwitch.isChecked() != rawEnabled) {
            boostSwitch.setChecked(rawEnabled, animate);
        }
        if (boostSlider.getProgress() != percent) {
            boostSlider.setProgress(percent);
        }
        levelSelector.setPercent(percent, animate);

        if (lastPercent != percent) {
            dial.setPercent(percent, animate && dashboardShown);
            lastPercent = percent;
        }
        if (lastEnabled != active) {
            dial.setBoostEnabled(active, animate && dashboardShown);
            lastEnabled = active;
        }

        gainBadge.setText(Prefs.dbLabel(percent));
        levelValue.setText(percent + "%");

        statusPill.setBackgroundResource(active
                ? R.drawable.bg_status_on : R.drawable.bg_status_off);
        statusText.setText(active ? R.string.notif_status_on : R.string.notif_status_off);
        statusText.setTextColor(getColor(active ? R.color.success : R.color.text_muted));
        statusDot.setBackgroundResource(active ? R.drawable.bg_dot_on : R.drawable.bg_dot_off);
        bgDot.setBackgroundResource(active ? R.drawable.bg_dot_on : R.drawable.bg_dot_off);
        waveform.setActive(active);

        int engine = SoundUpService.getEngineStatus();
        if (!active) {
            bgSub.setText(R.string.dash_status_sub_off);
        } else if (engine == BoostEngine.STATUS_UNSUPPORTED) {
            bgSub.setText(R.string.dash_status_sub_off);
        } else if (engine == BoostEngine.STATUS_WAITING) {
            bgSub.setText(R.string.dash_boost_waiting);
        } else {
            bgSub.setText(R.string.dash_status_sub_on);
        }

        boolean unsupported = active && SoundUpService.isRunning()
                && engine == BoostEngine.STATUS_UNSUPPORTED;
        limitCard.setVisibility(unsupported ? View.VISIBLE : View.GONE);
        if (unsupported) {
            limitText.setText(R.string.dash_boost_unsupported);
        }

        boolean showPerm = Prefs.isOnboarded(this) && !notificationsEnabled();
        permCard.setVisibility(showPerm ? View.VISIBLE : View.GONE);
    }

    private void confirmQuit() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.quit_title)
                .setMessage(R.string.quit_message)
                .setNegativeButton(R.string.quit_no, null)
                .setPositiveButton(R.string.quit_yes, (dialog, which) -> quitApp())
                .show();
    }

    private void quitApp() {
        startActivity(new Intent(this, QuitActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        overridePendingTransition(0, 0);
    }

    @Override
    public void onBackPressed() {
        if (!dashboardShown) {
            super.onBackPressed();
            return;
        }
        if (aboutExpanded) {
            setAboutExpanded(false, true);
            return;
        }
        moveTaskToBack(true);
        Toast.makeText(this, R.string.toast_background, Toast.LENGTH_SHORT).show();
    }

    private void scheduleAutoUpdateCheck() {
        if (autoCheckScheduled || !UpdateChecker.isConfigured()) {
            return;
        }
        autoCheckScheduled = true;
        dashboardRoot.postDelayed(() -> checkForUpdates(false), 2500);
    }

    private void checkForUpdates(boolean manual) {
        if (!UpdateChecker.isConfigured()) {
            if (manual) {
                Toast.makeText(this, R.string.update_not_configured, Toast.LENGTH_LONG).show();
            }
            return;
        }
        if (manual) {
            updateSub.setText(R.string.update_checking);
        }
        UpdateChecker.check(this, manual, result -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            updateSub.setText(R.string.update_sub);
            if (!result.success) {
                if (manual) {
                    Toast.makeText(this, R.string.update_error, Toast.LENGTH_SHORT).show();
                }
                return;
            }
            if (result.hasUpdate) {
                if (!manual && UpdateChecker.alreadyNotified(this, result.version)) {
                    return;
                }
                UpdateChecker.markNotified(this, result.version);
                showUpdateDialog(result);
            } else if (manual) {
                Toast.makeText(this, R.string.update_latest, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showUpdateDialog(UpdateChecker.Result result) {
        String message = getString(R.string.update_available_msg, result.version);
        String notes = result.notes == null ? "" : result.notes.trim();
        if (!notes.isEmpty()) {
            if (notes.length() > 900) {
                notes = notes.substring(0, 900) + "…";
            }
            message = message + "\n\n" + notes;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.update_available_title)
                .setMessage(message)
                .setNegativeButton(R.string.update_later, null)
                .setPositiveButton(R.string.update_download,
                        (dialog, which) -> openUpdateUrl(result.url))
                .show();
    }

    private void openUpdateUrl(String url) {
        String target = (url == null || url.isEmpty())
                ? "https://github.com/" + UpdateChecker.REPO + "/releases/latest"
                : url;
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(target)));
        } catch (Throwable ignored) {
            Toast.makeText(this, R.string.update_error, Toast.LENGTH_SHORT).show();
        }
    }

    private void setAboutExpanded(boolean expand, boolean animate) {
        if (aboutExpanded == expand && aboutBody.getVisibility() == (expand
                ? View.VISIBLE : View.GONE)) {
            return;
        }
        aboutExpanded = expand;
        aboutChevron.setImageResource(expand
                ? R.drawable.ic_chevron_up : R.drawable.ic_chevron_down);
        aboutChevron.setContentDescription(getString(
                expand ? R.string.cd_collapse : R.string.cd_expand));

        if (!animate) {
            aboutBody.setVisibility(expand ? View.VISIBLE : View.GONE);
            ViewGroup.LayoutParams lp = aboutBody.getLayoutParams();
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            aboutBody.setLayoutParams(lp);
            return;
        }

        if (expand) {
            int width = aboutCard.getWidth() - aboutBody.getPaddingLeft()
                    - aboutBody.getPaddingRight();
            if (width <= 0) {
                width = getResources().getDisplayMetrics().widthPixels - Ui.dp(this, 90);
            }
            aboutBody.measure(
                    View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            final int target = aboutBody.getMeasuredHeight();
            ViewGroup.LayoutParams lp = aboutBody.getLayoutParams();
            lp.height = 0;
            aboutBody.setLayoutParams(lp);
            aboutBody.setVisibility(View.VISIBLE);
            aboutBody.setAlpha(0f);
            android.animation.ValueAnimator animator =
                    android.animation.ValueAnimator.ofInt(0, target);
            animator.setDuration(280);
            animator.setInterpolator(new DecelerateInterpolator());
            animator.addUpdateListener(a -> {
                ViewGroup.LayoutParams params = aboutBody.getLayoutParams();
                params.height = (int) a.getAnimatedValue();
                aboutBody.setLayoutParams(params);
            });
            animator.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(android.animation.Animator animation) {
                    ViewGroup.LayoutParams params = aboutBody.getLayoutParams();
                    params.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                    aboutBody.setLayoutParams(params);
                }
            });
            animator.start();
            aboutBody.animate().alpha(1f).setDuration(260).start();
        } else {
            final int from = aboutBody.getHeight();
            android.animation.ValueAnimator animator =
                    android.animation.ValueAnimator.ofInt(from, 0);
            animator.setDuration(220);
            animator.addUpdateListener(a -> {
                ViewGroup.LayoutParams params = aboutBody.getLayoutParams();
                params.height = (int) a.getAnimatedValue();
                aboutBody.setLayoutParams(params);
            });
            animator.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(android.animation.Animator animation) {
                    aboutBody.setVisibility(View.GONE);
                    ViewGroup.LayoutParams params = aboutBody.getLayoutParams();
                    params.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                    aboutBody.setLayoutParams(params);
                    aboutBody.setAlpha(1f);
                }
            });
            animator.start();
        }
    }

    private void animateOnboarding() {
        View logoBlock = findViewById(R.id.onboard_logo_block);
        View logo = findViewById(R.id.onboard_logo);
        logoBlock.setAlpha(0f);
        logoBlock.setScaleX(0.92f);
        logoBlock.setScaleY(0.92f);
        logo.animate().scaleX(1.06f).scaleY(1.06f).setDuration(1400)
                .setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> logo.animate().scaleX(1f).scaleY(1f)
                        .setDuration(700).start())
                .start();
        logoBlock.animate().alpha(1f).scaleX(1f).scaleY(1f)
                .setDuration(620)
                .setInterpolator(new OvershootInterpolator(0.7f))
                .start();

        fadeUp(findViewById(R.id.onboard_kicker), 120);
        fadeUp(findViewById(R.id.onboard_headline), 170);
        fadeUp(findViewById(R.id.onboard_headline_accent), 220);
        fadeUp(findViewById(R.id.onboard_sub), 280);
        fadeUp(findViewById(R.id.feature_1), 360);
        fadeUp(findViewById(R.id.feature_2), 420);
        fadeUp(findViewById(R.id.feature_3), 480);
        fadeUp(findViewById(R.id.onboard_notice), 550);
        fadeUp(findViewById(R.id.onboard_cta), 620);
        fadeUp(findViewById(R.id.onboard_skip), 680);
        fadeUp(findViewById(R.id.onboard_footer), 720);
    }

    private void animateDashboardChildren(long baseDelay) {
        View hero = findViewById(R.id.hero_card);
        View status = findViewById(R.id.status_card);
        View about = findViewById(R.id.about_card);
        View header = findViewById(R.id.dashboard_header);
        View footer = findViewById(R.id.footer);

        fadeUp(header, baseDelay);
        fadeUp(hero, baseDelay + 70);
        fadeUp(status, baseDelay + 140);
        fadeUp(about, baseDelay + 210);
        fadeUp(footer, baseDelay + 260);
    }

    private void fadeUp(View view, long delay) {
        if (view == null) {
            return;
        }
        view.setAlpha(0f);
        view.setTranslationY(Ui.dp(this, 16));
        view.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(delay)
                .setDuration(520)
                .setInterpolator(new DecelerateInterpolator(1.4f))
                .start();
    }
}
