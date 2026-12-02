package com.bloqueads.view;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ArgbEvaluator;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.bloqueads.model.VpnState;

import java.text.NumberFormat;
import java.util.Locale;

/**
 * 100% programmatic UI for MainActivity (zero XML layouts).
 * Minimalist editorial light theme with warm alabaster canvas and obsidian accents.
 */
public final class MainView {

    private static final int COLOR_BG_CANVAS = Color.parseColor("#111214");
    private static final int COLOR_SURFACE = Color.parseColor("#181A1E");
    private static final int COLOR_BORDER = Color.parseColor("#262930");
    private static final int COLOR_DIVIDER = Color.parseColor("#23262C");
    private static final int COLOR_INK_PRIMARY = Color.parseColor("#F2F1EC");
    private static final int COLOR_INK_SECONDARY = Color.parseColor("#9B9EA6");
    private static final int COLOR_INK_MUTED = Color.parseColor("#6E717A");
    private static final int COLOR_EMERALD = Color.parseColor("#6EC4A7");
    private static final int COLOR_CRIMSON = Color.parseColor("#DE7B7B");
    private static final int COLOR_ALABASTER = Color.parseColor("#F2F1EC");
    private static final int COLOR_STOP_BTN_BG = Color.parseColor("#1C1E23");
    private static final int COLOR_STOP_BTN_BORDER = Color.parseColor("#323640");
    private static final int COLOR_IDLE_PILL_BG = Color.parseColor("#1B1D22");
    private static final int COLOR_IDLE_PILL_BORDER = Color.parseColor("#2A2D35");
    private static final int COLOR_ACTIVE_PILL_BG = Color.parseColor("#13231D");
    private static final int COLOR_ACTIVE_PILL_BORDER = Color.parseColor("#1F3D33");

    private final FrameLayout rootContainer;
    private final ScrollView scrollRoot;
    private final LinearLayout contentLayout;
    private final ShieldControlView shieldControl;
    private final TextView headlineTextView;
    private final LinearLayout statusPill;
    private final View statusDot;
    private final GradientDrawable statusDotDrawable;
    private final GradientDrawable statusPillDrawable;
    private final TextView subtitleTextView;
    private final Button toggleButton;
    private final GradientDrawable buttonDrawable;
    private final TextView settingsButton;
    private final TextView totalCountTextView;
    private final TextView blockedCountTextView;
    private final TextView lastDomainTextView;
    private final NumberFormat numberFormat = NumberFormat.getIntegerInstance(Locale.getDefault());
    private final ArgbEvaluator argbEvaluator = new ArgbEvaluator();

    private VpnState.Status lastRenderedStatus = null;
    private boolean isVisualActive = false;
    private AnimatorSet introAnimatorSet;
    private AnimatorSet stateAnimatorSet;

    public MainView(Context context) {
        rootContainer = new FrameLayout(context);
        rootContainer.setBackgroundColor(COLOR_BG_CANVAS);
        rootContainer.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        scrollRoot = new ScrollView(context);
        scrollRoot.setFillViewport(true);
        scrollRoot.setBackgroundColor(COLOR_BG_CANVAS);
        scrollRoot.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scrollRoot.setVerticalScrollBarEnabled(false);
        scrollRoot.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
        rootContainer.addView(scrollRoot);

        contentLayout = new LinearLayout(context);
        contentLayout.setOrientation(LinearLayout.VERTICAL);
        contentLayout.setGravity(Gravity.CENTER_HORIZONTAL);
        int baseHorizontal = dp(context, 24);
        int baseVertical = dp(context, 28);
        contentLayout.setPadding(baseHorizontal, baseVertical, baseHorizontal, baseVertical);
        contentLayout.setLayoutParams(new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));
        scrollRoot.addView(contentLayout);

        applySystemBarInsets(context, baseHorizontal, baseVertical);

        // 1. Minimal Brand Header
        LinearLayout headerRow = new LinearLayout(context);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams headerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        headerParams.topMargin = dp(context, 8);
        headerParams.bottomMargin = dp(context, 28);
        headerRow.setLayoutParams(headerParams);

        TextView brandTitle = new TextView(context);
        brandTitle.setText("BloqueAds");
        brandTitle.setTextColor(COLOR_INK_PRIMARY);
        brandTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        brandTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        brandTitle.setLetterSpacing(-0.02f);

        TextView badgeText = new TextView(context);
        badgeText.setText("DNS SINKHOLE");
        badgeText.setTextColor(COLOR_INK_SECONDARY);
        badgeText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        badgeText.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        badgeText.setLetterSpacing(0.12f);
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setColor(Color.parseColor("#1E2025"));
        badgeBg.setCornerRadius(dp(context, 99));
        badgeText.setBackground(badgeBg);
        badgeText.setPadding(dp(context, 10), dp(context, 4), dp(context, 10), dp(context, 4));
        LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        badgeParams.setMarginStart(dp(context, 10));
        badgeText.setLayoutParams(badgeParams);

        View headerSpacer = new View(context);
        headerSpacer.setLayoutParams(new LinearLayout.LayoutParams(0, 0, 1f));

        settingsButton = new TextView(context);
        settingsButton.setText("Ajustes");
        settingsButton.setTextColor(COLOR_INK_PRIMARY);
        settingsButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        settingsButton.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        GradientDrawable settingsBg = new GradientDrawable();
        settingsBg.setColor(COLOR_STOP_BTN_BG);
        settingsBg.setCornerRadius(dp(context, 99));
        settingsBg.setStroke(dp(context, 1), COLOR_IDLE_PILL_BORDER);
        settingsButton.setBackground(settingsBg);
        settingsButton.setPadding(dp(context, 14), dp(context, 7), dp(context, 14), dp(context, 7));
        settingsButton.setClickable(true);
        settingsButton.setFocusable(true);
        settingsButton.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.animate().scaleX(0.96f).scaleY(0.96f).alpha(0.8f).setDuration(80L).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(120L).start();
                    break;
                default:
                    break;
            }
            return false;
        });

        headerRow.addView(brandTitle);
        headerRow.addView(badgeText);
        headerRow.addView(headerSpacer);
        headerRow.addView(settingsButton);
        contentLayout.addView(headerRow);

        // Top flexible spacer
        contentLayout.addView(createSpacer(context));

        // 2. Hero Shield Medallion
        shieldControl = new ShieldControlView(context);
        int shieldSize = dp(context, 184);
        LinearLayout.LayoutParams shieldParams = new LinearLayout.LayoutParams(shieldSize, shieldSize);
        shieldParams.bottomMargin = dp(context, 24);
        shieldControl.setLayoutParams(shieldParams);
        contentLayout.addView(shieldControl);

        // 3. Status Headline + Pill Subtitle
        headlineTextView = new TextView(context);
        headlineTextView.setGravity(Gravity.CENTER);
        headlineTextView.setTextColor(COLOR_INK_PRIMARY);
        headlineTextView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        headlineTextView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        headlineTextView.setLetterSpacing(-0.02f);
        LinearLayout.LayoutParams headlineParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        headlineParams.bottomMargin = dp(context, 10);
        headlineTextView.setLayoutParams(headlineParams);
        contentLayout.addView(headlineTextView);

        statusPill = new LinearLayout(context);
        statusPill.setOrientation(LinearLayout.HORIZONTAL);
        statusPill.setGravity(Gravity.CENTER_VERTICAL);
        statusPillDrawable = new GradientDrawable();
        statusPillDrawable.setCornerRadius(dp(context, 99));
        statusPillDrawable.setStroke(dp(context, 1), COLOR_BORDER);
        statusPill.setBackground(statusPillDrawable);
        statusPill.setPadding(dp(context, 14), dp(context, 6), dp(context, 14), dp(context, 6));
        LinearLayout.LayoutParams pillParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        pillParams.bottomMargin = dp(context, 28);
        statusPill.setLayoutParams(pillParams);

        statusDot = new View(context);
        statusDotDrawable = new GradientDrawable();
        statusDotDrawable.setShape(GradientDrawable.OVAL);
        statusDot.setBackground(statusDotDrawable);
        int dotSize = dp(context, 7);
        LinearLayout.LayoutParams dotParams = new LinearLayout.LayoutParams(dotSize, dotSize);
        dotParams.setMarginEnd(dp(context, 8));
        statusDot.setLayoutParams(dotParams);

        subtitleTextView = new TextView(context);
        subtitleTextView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        subtitleTextView.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));

        statusPill.addView(statusDot);
        statusPill.addView(subtitleTextView);
        contentLayout.addView(statusPill);

        // 4. Primary Action Pill Button (direct GradientDrawable without RippleDrawable white-dot noise)
        buttonDrawable = new GradientDrawable();
        buttonDrawable.setCornerRadius(dp(context, 28));

        toggleButton = new Button(context);
        toggleButton.setAllCaps(false);
        toggleButton.setStateListAnimator(null);
        toggleButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        toggleButton.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        toggleButton.setLetterSpacing(0.01f);
        toggleButton.setBackground(buttonDrawable);
        toggleButton.setElevation(dp(context, 1));
        toggleButton.setOnTouchListener((v, event) -> {
            if (!v.isEnabled()) {
                return false;
            }
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.animate().scaleX(0.97f).scaleY(0.97f).alpha(0.88f).setDuration(90L).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(140L).start();
                    break;
                default:
                    break;
            }
            return false;
        });
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(
                dp(context, 260),
                dp(context, 54)
        );
        buttonParams.bottomMargin = dp(context, 32);
        toggleButton.setLayoutParams(buttonParams);
        contentLayout.addView(toggleButton);

        // Bottom flexible spacer
        contentLayout.addView(createSpacer(context));

        // 5. Elevated Telemetry Card
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(COLOR_SURFACE);
        cardBg.setCornerRadius(dp(context, 20));
        cardBg.setStroke(dp(context, 1), COLOR_BORDER);
        card.setBackground(cardBg);
        card.setElevation(dp(context, 2));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        cardParams.topMargin = dp(context, 8);
        card.setLayoutParams(cardParams);

        // Two-column metrics row
        LinearLayout metricsRow = new LinearLayout(context);
        metricsRow.setOrientation(LinearLayout.HORIZONTAL);
        metricsRow.setBaselineAligned(false);
        metricsRow.setPadding(0, dp(context, 18), 0, dp(context, 18));

        totalCountTextView = createMetricValueView(context, COLOR_INK_PRIMARY);
        blockedCountTextView = createMetricValueView(context, COLOR_INK_PRIMARY);

        LinearLayout leftMetric = buildMetricColumn(context, totalCountTextView, "CONSULTAS DNS");
        LinearLayout rightMetric = buildMetricColumn(context, blockedCountTextView, "BLOQUEADOS");

        View verticalDivider = new View(context);
        verticalDivider.setBackgroundColor(COLOR_DIVIDER);
        LinearLayout.LayoutParams vDivParams = new LinearLayout.LayoutParams(
                dp(context, 1),
                ViewGroup.LayoutParams.MATCH_PARENT
        );
        vDivParams.topMargin = dp(context, 4);
        vDivParams.bottomMargin = dp(context, 4);
        verticalDivider.setLayoutParams(vDivParams);

        metricsRow.addView(leftMetric);
        metricsRow.addView(verticalDivider);
        metricsRow.addView(rightMetric);
        card.addView(metricsRow);

        // Horizontal divider
        View horizontalDivider = new View(context);
        horizontalDivider.setBackgroundColor(COLOR_DIVIDER);
        horizontalDivider.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(context, 1)
        ));
        card.addView(horizontalDivider);

        // Footer row: last blocked domain
        LinearLayout footerRow = new LinearLayout(context);
        footerRow.setOrientation(LinearLayout.VERTICAL);
        footerRow.setPadding(dp(context, 20), dp(context, 14), dp(context, 20), dp(context, 16));

        TextView lastLabel = new TextView(context);
        lastLabel.setText("\u00daLTIMO DOMINIO BLOQUEADO");
        lastLabel.setTextColor(COLOR_INK_MUTED);
        lastLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        lastLabel.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        lastLabel.setLetterSpacing(0.10f);
        LinearLayout.LayoutParams lastLabelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        lastLabelParams.bottomMargin = dp(context, 4);
        lastLabel.setLayoutParams(lastLabelParams);

        lastDomainTextView = new TextView(context);
        lastDomainTextView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        lastDomainTextView.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        lastDomainTextView.setSingleLine(true);
        lastDomainTextView.setEllipsize(TextUtils.TruncateAt.MIDDLE);

        footerRow.addView(lastLabel);
        footerRow.addView(lastDomainTextView);
        card.addView(footerRow);

        contentLayout.addView(card);

        render(VpnState.Status.STOPPED, 0L, 0L, null);
    }

    public View getRootView() {
        return rootContainer;
    }

    public void playIntroAnimation() {
        cancelAnimations();

        Context context = rootContainer.getContext();
        final LinearLayout introOverlay = new LinearLayout(context);
        introOverlay.setOrientation(LinearLayout.VERTICAL);
        introOverlay.setGravity(Gravity.CENTER);
        introOverlay.setBackgroundColor(COLOR_BG_CANVAS);
        introOverlay.setClickable(true);
        introOverlay.setFocusable(true);
        introOverlay.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        ShieldControlView introShield = new ShieldControlView(context);
        introShield.setClickable(false);
        introShield.setFocusable(false);
        int shieldSize = dp(context, 96);
        LinearLayout.LayoutParams introShieldParams = new LinearLayout.LayoutParams(shieldSize, shieldSize);
        introShieldParams.gravity = Gravity.CENTER_HORIZONTAL;
        introShieldParams.bottomMargin = dp(context, 24);
        introShield.setLayoutParams(introShieldParams);
        introShield.setAlpha(0f);
        introShield.setTranslationY(dp(context, 16));
        introShield.setScaleX(0.88f);
        introShield.setScaleY(0.88f);

        TextView introTitle = new TextView(context);
        introTitle.setText("BloqueAds");
        introTitle.setGravity(Gravity.CENTER);
        introTitle.setTextColor(COLOR_INK_PRIMARY);
        introTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 36);
        introTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        introTitle.setLetterSpacing(-0.02f);
        introTitle.setAlpha(0f);
        introTitle.setTranslationY(dp(context, 14));
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        titleParams.gravity = Gravity.CENTER_HORIZONTAL;
        titleParams.bottomMargin = dp(context, 14);
        introTitle.setLayoutParams(titleParams);

        View hairline = new View(context);
        GradientDrawable hairlineBg = new GradientDrawable();
        hairlineBg.setColor(Color.parseColor("#3A3E48"));
        hairlineBg.setCornerRadius(dp(context, 2));
        hairline.setBackground(hairlineBg);
        hairline.setScaleX(0f);
        LinearLayout.LayoutParams lineParams = new LinearLayout.LayoutParams(dp(context, 56), dp(context, 2));
        lineParams.gravity = Gravity.CENTER_HORIZONTAL;
        lineParams.bottomMargin = dp(context, 14);
        hairline.setLayoutParams(lineParams);

        TextView introCaption = new TextView(context);
        introCaption.setText("DNS SINKHOLE");
        introCaption.setGravity(Gravity.CENTER);
        introCaption.setTextColor(Color.parseColor("#8F939D"));
        introCaption.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        introCaption.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        introCaption.setLetterSpacing(0.24f);
        introCaption.setAlpha(0f);
        introCaption.setTranslationY(dp(context, 8));
        LinearLayout.LayoutParams captionParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        captionParams.gravity = Gravity.CENTER_HORIZONTAL;
        captionParams.bottomMargin = dp(context, 32);
        introCaption.setLayoutParams(captionParams);

        FrameLayout progressTrack = new FrameLayout(context);
        GradientDrawable trackBg = new GradientDrawable();
        trackBg.setColor(Color.parseColor("#22252D"));
        trackBg.setCornerRadius(dp(context, 99));
        progressTrack.setBackground(trackBg);
        progressTrack.setAlpha(0f);
        LinearLayout.LayoutParams trackParams = new LinearLayout.LayoutParams(dp(context, 128), dp(context, 3));
        trackParams.gravity = Gravity.CENTER_HORIZONTAL;
        progressTrack.setLayoutParams(trackParams);

        View progressFill = new View(context);
        GradientDrawable fillBg = new GradientDrawable();
        fillBg.setColor(Color.parseColor("#DCDAD3"));
        fillBg.setCornerRadius(dp(context, 99));
        progressFill.setBackground(fillBg);
        progressFill.setPivotX(0f);
        progressFill.setScaleX(0f);
        progressFill.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
        progressTrack.addView(progressFill);

        introOverlay.addView(introShield);
        introOverlay.addView(introTitle);
        introOverlay.addView(hairline);
        introOverlay.addView(introCaption);
        introOverlay.addView(progressTrack);
        rootContainer.addView(introOverlay);

        scrollRoot.setAlpha(0f);
        scrollRoot.setTranslationY(dp(context, 16));

        DecelerateInterpolator decel = new DecelerateInterpolator(1.8f);
        AccelerateDecelerateInterpolator smooth = new AccelerateDecelerateInterpolator();

        // Phase 1: Staggered Entrance (~0..780ms)
        AnimatorSet shieldIn = new AnimatorSet();
        shieldIn.playTogether(
                ObjectAnimator.ofFloat(introShield, View.ALPHA, 0f, 1f),
                ObjectAnimator.ofFloat(introShield, View.TRANSLATION_Y, dp(context, 16), 0f),
                ObjectAnimator.ofFloat(introShield, View.SCALE_X, 0.88f, 1f),
                ObjectAnimator.ofFloat(introShield, View.SCALE_Y, 0.88f, 1f)
        );
        shieldIn.setDuration(520L);
        shieldIn.setInterpolator(decel);

        AnimatorSet titleIn = new AnimatorSet();
        titleIn.playTogether(
                ObjectAnimator.ofFloat(introTitle, View.ALPHA, 0f, 1f),
                ObjectAnimator.ofFloat(introTitle, View.TRANSLATION_Y, dp(context, 14), 0f)
        );
        titleIn.setStartDelay(180L);
        titleIn.setDuration(520L);
        titleIn.setInterpolator(decel);

        AnimatorSet detailIn = new AnimatorSet();
        detailIn.playTogether(
                ObjectAnimator.ofFloat(hairline, View.SCALE_X, 0f, 1f),
                ObjectAnimator.ofFloat(introCaption, View.ALPHA, 0f, 1f),
                ObjectAnimator.ofFloat(introCaption, View.TRANSLATION_Y, dp(context, 8), 0f)
        );
        detailIn.setStartDelay(340L);
        detailIn.setDuration(440L);
        detailIn.setInterpolator(decel);

        AnimatorSet entranceSet = new AnimatorSet();
        entranceSet.playTogether(shieldIn, titleIn, detailIn);

        // Phase 2: Composed Hold + Progress Sweep (~1700ms)
        ObjectAnimator trackFadeIn = ObjectAnimator.ofFloat(progressTrack, View.ALPHA, 0f, 1f);
        trackFadeIn.setDuration(260L);

        ObjectAnimator sweepFill = ObjectAnimator.ofFloat(progressFill, View.SCALE_X, 0f, 1f);
        sweepFill.setDuration(1600L);
        sweepFill.setInterpolator(smooth);

        AnimatorSet calmBreath = new AnimatorSet();
        calmBreath.playTogether(
                ObjectAnimator.ofFloat(introShield, View.SCALE_X, 1f, 1.03f, 1f),
                ObjectAnimator.ofFloat(introShield, View.SCALE_Y, 1f, 1.03f, 1f)
        );
        calmBreath.setDuration(1600L);
        calmBreath.setInterpolator(smooth);

        AnimatorSet holdSet = new AnimatorSet();
        holdSet.playTogether(trackFadeIn, sweepFill, calmBreath);

        // Phase 3: Smooth Crossfade Exit (~500ms)
        AnimatorSet exitSet = new AnimatorSet();
        exitSet.playTogether(
                ObjectAnimator.ofFloat(introOverlay, View.ALPHA, 1f, 0f),
                ObjectAnimator.ofFloat(introOverlay, View.TRANSLATION_Y, 0f, -dp(context, 12)),
                ObjectAnimator.ofFloat(scrollRoot, View.ALPHA, 0f, 1f),
                ObjectAnimator.ofFloat(scrollRoot, View.TRANSLATION_Y, dp(context, 16), 0f)
        );
        exitSet.setStartDelay(120L);
        exitSet.setDuration(500L);
        exitSet.setInterpolator(smooth);

        introAnimatorSet = new AnimatorSet();
        introAnimatorSet.playSequentially(entranceSet, holdSet, exitSet);
        introAnimatorSet.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                scrollRoot.setAlpha(1f);
                scrollRoot.setTranslationY(0f);
                rootContainer.removeView(introOverlay);
                introAnimatorSet = null;
            }
        });
        introAnimatorSet.start();
    }

    public void cancelAnimations() {
        if (introAnimatorSet != null) {
            introAnimatorSet.cancel();
            introAnimatorSet = null;
        }
        if (stateAnimatorSet != null) {
            stateAnimatorSet.cancel();
            stateAnimatorSet = null;
        }
        shieldControl.cancelTransition();
    }

    public void setOnToggleClickListener(View.OnClickListener listener) {
        toggleButton.setOnClickListener(listener);
        shieldControl.setOnClickListener(listener);
    }

    public void setOnSettingsClickListener(View.OnClickListener listener) {
        settingsButton.setOnClickListener(listener);
    }

    public void render(VpnState.Status status, long totalQueries, long blockedQueries, String lastBlockedDomain) {
        boolean animateTransition = (lastRenderedStatus != null);
        if (status != lastRenderedStatus) {
            lastRenderedStatus = status;
            shieldControl.setStatus(status, animateTransition);
            applyStatusVisuals(status, animateTransition);
        }

        totalCountTextView.setText(numberFormat.format(totalQueries));
        blockedCountTextView.setText(numberFormat.format(blockedQueries));
        blockedCountTextView.setTextColor(blockedQueries > 0 ? COLOR_EMERALD : COLOR_INK_PRIMARY);

        if (lastBlockedDomain != null && !lastBlockedDomain.isEmpty()) {
            lastDomainTextView.setText(lastBlockedDomain);
            lastDomainTextView.setTextColor(COLOR_INK_PRIMARY);
        } else {
            lastDomainTextView.setText("Ninguno a\u00fan");
            lastDomainTextView.setTextColor(COLOR_INK_MUTED);
        }
    }

    private void applyStatusVisuals(VpnState.Status status, boolean animate) {
        if (status == VpnState.Status.STARTING) {
            toggleButton.setEnabled(false);
            shieldControl.setEnabled(false);
            return;
        }

        boolean targetActive = (status == VpnState.Status.RUNNING);
        toggleButton.setEnabled(true);
        shieldControl.setEnabled(true);

        if (targetActive) {
            headlineTextView.setText("Protecci\u00f3n activa");
            subtitleTextView.setText("Filtrado DNS local \u00b7 IPv4 / IPv6");
            toggleButton.setText("Detener protecci\u00f3n");
        } else {
            headlineTextView.setText("Protecci\u00f3n inactiva");
            subtitleTextView.setText("Tr\u00e1fico DNS sin filtrar");
            toggleButton.setText("Activar protecci\u00f3n");
        }

        if (!animate) {
            isVisualActive = targetActive;
            applyStateFraction(targetActive ? 1f : 0f);
            return;
        }

        if (targetActive == isVisualActive) {
            return;
        }
        isVisualActive = targetActive;

        if (stateAnimatorSet != null) {
            stateAnimatorSet.cancel();
        }

        float startFraction = targetActive ? 0f : 1f;
        float endFraction = targetActive ? 1f : 0f;

        ValueAnimator colorMorph = ValueAnimator.ofFloat(startFraction, endFraction);
        colorMorph.setDuration(320L);
        colorMorph.setInterpolator(new AccelerateDecelerateInterpolator());
        colorMorph.addUpdateListener(anim -> applyStateFraction((float) anim.getAnimatedValue()));

        Context context = rootContainer.getContext();
        float liftOffset = dp(context, 6);

        AnimatorSet textSwap = new AnimatorSet();
        textSwap.playTogether(
                ObjectAnimator.ofFloat(headlineTextView, View.ALPHA, 0.35f, 1f),
                ObjectAnimator.ofFloat(headlineTextView, View.TRANSLATION_Y, liftOffset, 0f),
                ObjectAnimator.ofFloat(statusPill, View.ALPHA, 0.35f, 1f),
                ObjectAnimator.ofFloat(statusPill, View.TRANSLATION_Y, liftOffset, 0f)
        );
        textSwap.setDuration(260L);
        textSwap.setInterpolator(new DecelerateInterpolator(1.5f));

        AnimatorSet btnPulse = new AnimatorSet();
        btnPulse.playTogether(
                ObjectAnimator.ofFloat(toggleButton, View.SCALE_X, toggleButton.getScaleX(), 0.96f, 1.015f, 1f),
                ObjectAnimator.ofFloat(toggleButton, View.SCALE_Y, toggleButton.getScaleY(), 0.96f, 1.015f, 1f)
        );
        btnPulse.setDuration(300L);
        btnPulse.setInterpolator(new DecelerateInterpolator(1.5f));

        stateAnimatorSet = new AnimatorSet();
        stateAnimatorSet.playTogether(colorMorph, textSwap, btnPulse);
        stateAnimatorSet.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                headlineTextView.setAlpha(1f);
                headlineTextView.setTranslationY(0f);
                statusPill.setAlpha(1f);
                statusPill.setTranslationY(0f);
                toggleButton.setScaleX(1f);
                toggleButton.setScaleY(1f);
                toggleButton.setAlpha(1f);
                stateAnimatorSet = null;
            }
        });
        stateAnimatorSet.start();
    }

    private void applyStateFraction(float fraction) {
        int strokeWidth = dp(scrollRoot.getContext(), 1);
        subtitleTextView.setTextColor(lerpColor(COLOR_INK_SECONDARY, COLOR_EMERALD, fraction));
        statusDotDrawable.setColor(lerpColor(COLOR_INK_MUTED, COLOR_EMERALD, fraction));
        statusPillDrawable.setColor(lerpColor(COLOR_IDLE_PILL_BG, COLOR_ACTIVE_PILL_BG, fraction));
        statusPillDrawable.setStroke(strokeWidth, lerpColor(COLOR_IDLE_PILL_BORDER, COLOR_ACTIVE_PILL_BORDER, fraction));

        toggleButton.setTextColor(lerpColor(COLOR_BG_CANVAS, COLOR_CRIMSON, fraction));
        buttonDrawable.setColor(lerpColor(COLOR_ALABASTER, COLOR_STOP_BTN_BG, fraction));
        buttonDrawable.setStroke(strokeWidth, lerpColor(COLOR_ALABASTER, COLOR_STOP_BTN_BORDER, fraction));
    }

    private int lerpColor(int from, int to, float fraction) {
        return (int) argbEvaluator.evaluate(fraction, from, to);
    }

    private void applySystemBarInsets(Context context, final int baseH, final int baseV) {
        rootContainer.setOnApplyWindowInsetsListener((v, insets) -> {
            int topInset;
            int bottomInset;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                topInset = bars.top;
                bottomInset = bars.bottom;
            } else {
                topInset = insets.getSystemWindowInsetTop();
                bottomInset = insets.getSystemWindowInsetBottom();
            }
            contentLayout.setPadding(baseH, baseV + topInset, baseH, baseV + bottomInset);
            return insets;
        });
    }

    private static View createSpacer(Context context) {
        View spacer = new View(context);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, 0, 1f);
        spacer.setLayoutParams(params);
        return spacer;
    }

    private static TextView createMetricValueView(Context context, int color) {
        TextView valueView = new TextView(context);
        valueView.setGravity(Gravity.CENTER);
        valueView.setTextColor(color);
        valueView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        valueView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        valueView.setFontFeatureSettings("tnum");
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        params.bottomMargin = dp(context, 4);
        valueView.setLayoutParams(params);
        return valueView;
    }

    private static LinearLayout buildMetricColumn(Context context, TextView valueView, String labelText) {
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams colParams = new LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
        );
        column.setLayoutParams(colParams);
        column.setPadding(dp(context, 12), 0, dp(context, 12), 0);

        TextView labelView = new TextView(context);
        labelView.setText(labelText);
        labelView.setTextColor(COLOR_INK_MUTED);
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        labelView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        labelView.setLetterSpacing(0.10f);

        column.addView(valueView);
        column.addView(labelView);
        return column;
    }

    private static int dp(Context context, int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value,
                context.getResources().getDisplayMetrics()
        ));
    }
}
