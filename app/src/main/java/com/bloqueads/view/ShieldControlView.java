package com.bloqueads.view;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ArgbEvaluator;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;

import com.bloqueads.model.VpnState;

/**
 * Custom anti-aliased vector medallion with smooth activation/deactivation transitions
 * and zero neon or transient yellow flashes.
 */
public final class ShieldControlView extends View {

    private static final int IDLE_OUTER_FILL = Color.parseColor("#16181C");
    private static final int IDLE_OUTER_STROKE = Color.parseColor("#24272E");
    private static final int IDLE_MEDALLION_FILL = Color.parseColor("#1D2026");
    private static final int IDLE_MEDALLION_STROKE = Color.parseColor("#2E323B");
    private static final int IDLE_SHIELD_FILL = Color.parseColor("#252932");
    private static final int IDLE_SHIELD_STROKE = Color.parseColor("#E5E4DF");
    private static final int IDLE_GLYPH = Color.parseColor("#E5E4DF");
    private static final int IDLE_PULSE = Color.parseColor("#7B7F8A");

    private static final int ACTIVE_OUTER_FILL = Color.parseColor("#13241E");
    private static final int ACTIVE_OUTER_STROKE = Color.parseColor("#1F3B31");
    private static final int ACTIVE_MEDALLION_FILL = Color.parseColor("#1E5E4A");
    private static final int ACTIVE_MEDALLION_STROKE = Color.parseColor("#2A755D");
    private static final int ACTIVE_SHIELD_FILL = Color.parseColor("#246E57");
    private static final int ACTIVE_SHIELD_STROKE = Color.parseColor("#BFE3D6");
    private static final int ACTIVE_GLYPH = Color.parseColor("#F2F1EC");
    private static final int ACTIVE_PULSE = Color.parseColor("#6EC4A7");

    private final Paint outerRingFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint outerRingStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint medallionFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint medallionStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shieldFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shieldStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glyphPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pulseRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path shieldPath = new Path();
    private final Path checkPath = new Path();
    private final Path partialCheckPath = new Path();
    private final PathMeasure checkMeasure = new PathMeasure();
    private final RectF arcBounds = new RectF();
    private final ArgbEvaluator argbEvaluator = new ArgbEvaluator();
    private final float density;

    private boolean isActiveVisual = false;
    private float morphFraction = 0f;
    private float checkDrawProgress = 1f;
    private float pulseProgress = -1f;
    private int pulseColor = ACTIVE_PULSE;

    private AnimatorSet transitionAnimatorSet;

    public ShieldControlView(Context context) {
        super(context);
        this.density = context.getResources().getDisplayMetrics().density;

        setClickable(true);
        setFocusable(true);

        outerRingFillPaint.setStyle(Paint.Style.FILL);

        outerRingStrokePaint.setStyle(Paint.Style.STROKE);
        outerRingStrokePaint.setStrokeWidth(dp(1f));

        medallionFillPaint.setStyle(Paint.Style.FILL);

        medallionStrokePaint.setStyle(Paint.Style.STROKE);
        medallionStrokePaint.setStrokeWidth(dp(1.25f));

        shieldFillPaint.setStyle(Paint.Style.FILL);

        shieldStrokePaint.setStyle(Paint.Style.STROKE);
        shieldStrokePaint.setStrokeWidth(dp(2f));
        shieldStrokePaint.setStrokeJoin(Paint.Join.ROUND);

        glyphPaint.setStyle(Paint.Style.STROKE);
        glyphPaint.setStrokeWidth(dp(2.4f));
        glyphPaint.setStrokeCap(Paint.Cap.ROUND);
        glyphPaint.setStrokeJoin(Paint.Join.ROUND);

        pulseRingPaint.setStyle(Paint.Style.STROKE);
        pulseRingPaint.setStrokeWidth(dp(1.5f));

        applyMorphColors(0f);
    }

    /**
     * Updates the medallion state. STARTING preserves the current visual state without flashing
     * until RUNNING or STOPPED is reached.
     */
    public void setStatus(VpnState.Status newStatus, boolean animate) {
        if (newStatus == null || newStatus == VpnState.Status.STARTING) {
            return;
        }

        boolean targetActive = (newStatus == VpnState.Status.RUNNING);
        if (targetActive == isActiveVisual) {
            return;
        }
        isActiveVisual = targetActive;

        cancelTransition();

        if (!animate) {
            morphFraction = targetActive ? 1f : 0f;
            checkDrawProgress = 1f;
            pulseProgress = -1f;
            applyMorphColors(morphFraction);
            invalidate();
            return;
        }

        float startMorph = morphFraction;
        float endMorph = targetActive ? 1f : 0f;
        pulseColor = targetActive ? ACTIVE_PULSE : IDLE_PULSE;

        ValueAnimator colorMorph = ValueAnimator.ofFloat(startMorph, endMorph);
        colorMorph.setDuration(360L);
        colorMorph.setInterpolator(new AccelerateDecelerateInterpolator());
        colorMorph.addUpdateListener(anim -> {
            morphFraction = (float) anim.getAnimatedValue();
            applyMorphColors(morphFraction);
            invalidate();
        });

        ValueAnimator pulseAnim = ValueAnimator.ofFloat(0f, 1f);
        pulseAnim.setDuration(540L);
        pulseAnim.setInterpolator(new DecelerateInterpolator(2.0f));
        pulseAnim.addUpdateListener(anim -> {
            pulseProgress = (float) anim.getAnimatedValue();
            invalidate();
        });

        AnimatorSet scaleBounce = new AnimatorSet();
        scaleBounce.playTogether(
                ObjectAnimator.ofFloat(this, View.SCALE_X, getScaleX(), 0.94f, 1.03f, 1f),
                ObjectAnimator.ofFloat(this, View.SCALE_Y, getScaleY(), 0.94f, 1.03f, 1f)
        );
        scaleBounce.setDuration(360L);
        scaleBounce.setInterpolator(new DecelerateInterpolator(1.5f));

        transitionAnimatorSet = new AnimatorSet();
        if (targetActive) {
            checkDrawProgress = 0f;
            ValueAnimator checkAnim = ValueAnimator.ofFloat(0f, 1f);
            checkAnim.setStartDelay(90L);
            checkAnim.setDuration(300L);
            checkAnim.setInterpolator(new DecelerateInterpolator(1.6f));
            checkAnim.addUpdateListener(anim -> {
                checkDrawProgress = (float) anim.getAnimatedValue();
                invalidate();
            });
            transitionAnimatorSet.playTogether(colorMorph, pulseAnim, scaleBounce, checkAnim);
        } else {
            checkDrawProgress = 1f;
            transitionAnimatorSet.playTogether(colorMorph, pulseAnim, scaleBounce);
        }

        transitionAnimatorSet.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                pulseProgress = -1f;
                checkDrawProgress = 1f;
                setScaleX(1f);
                setScaleY(1f);
                transitionAnimatorSet = null;
                invalidate();
            }
        });
        transitionAnimatorSet.start();
    }

    public void cancelTransition() {
        if (transitionAnimatorSet != null) {
            transitionAnimatorSet.cancel();
            transitionAnimatorSet = null;
        }
    }

    private void applyMorphColors(float fraction) {
        outerRingFillPaint.setColor(lerpColor(IDLE_OUTER_FILL, ACTIVE_OUTER_FILL, fraction));
        outerRingStrokePaint.setColor(lerpColor(IDLE_OUTER_STROKE, ACTIVE_OUTER_STROKE, fraction));
        medallionFillPaint.setColor(lerpColor(IDLE_MEDALLION_FILL, ACTIVE_MEDALLION_FILL, fraction));
        medallionStrokePaint.setColor(lerpColor(IDLE_MEDALLION_STROKE, ACTIVE_MEDALLION_STROKE, fraction));
        shieldFillPaint.setColor(lerpColor(IDLE_SHIELD_FILL, ACTIVE_SHIELD_FILL, fraction));
        shieldStrokePaint.setColor(lerpColor(IDLE_SHIELD_STROKE, ACTIVE_SHIELD_STROKE, fraction));
        glyphPaint.setColor(lerpColor(IDLE_GLYPH, ACTIVE_GLYPH, fraction));
    }

    private int lerpColor(int from, int to, float fraction) {
        return (int) argbEvaluator.evaluate(fraction, from, to);
    }

    @Override
    protected void onDetachedFromWindow() {
        cancelTransition();
        super.onDetachedFromWindow();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) {
            return super.onTouchEvent(event);
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                animate().scaleX(0.95f).scaleY(0.95f).setDuration(90L).start();
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                animate().scaleX(1f).scaleY(1f).setDuration(140L).start();
                break;
            default:
                break;
        }
        return super.onTouchEvent(event);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        float cx = getWidth() * 0.5f;
        float cy = getHeight() * 0.5f;
        float maxRadius = Math.min(getWidth(), getHeight()) * 0.5f - dp(2f);
        float outerRadius = maxRadius;
        float innerRadius = maxRadius * 0.74f;

        // Outer architectural halo
        canvas.drawCircle(cx, cy, outerRadius, outerRingFillPaint);
        canvas.drawCircle(cx, cy, outerRadius, outerRingStrokePaint);

        // Subtle geometric expanding ring on state toggle (no glow)
        if (pulseProgress >= 0f && pulseProgress <= 1f) {
            float radius = innerRadius + (outerRadius - innerRadius) * pulseProgress;
            int alpha = Math.round(115f * (1f - pulseProgress));
            pulseRingPaint.setColor(pulseColor);
            pulseRingPaint.setAlpha(alpha);
            canvas.drawCircle(cx, cy, radius, pulseRingPaint);
        }

        // Inner elevated medallion
        canvas.drawCircle(cx, cy, innerRadius, medallionFillPaint);
        canvas.drawCircle(cx, cy, innerRadius, medallionStrokePaint);

        // Centered geometric shield
        float sw = innerRadius * 0.68f;
        float sh = innerRadius * 0.78f;
        float topY = cy - sh * 0.52f;
        float shoulderY = topY + sh * 0.16f;
        float midY = cy + sh * 0.06f;
        float bottomY = cy + sh * 0.54f;

        shieldPath.reset();
        shieldPath.moveTo(cx, topY);
        shieldPath.lineTo(cx + sw * 0.52f, shoulderY);
        shieldPath.lineTo(cx + sw * 0.52f, midY);
        shieldPath.cubicTo(
                cx + sw * 0.52f, cy + sh * 0.34f,
                cx + sw * 0.24f, cy + sh * 0.46f,
                cx, bottomY
        );
        shieldPath.cubicTo(
                cx - sw * 0.24f, cy + sh * 0.46f,
                cx - sw * 0.52f, cy + sh * 0.34f,
                cx - sw * 0.52f, midY
        );
        shieldPath.lineTo(cx - sw * 0.52f, shoulderY);
        shieldPath.close();

        canvas.drawPath(shieldPath, shieldFillPaint);
        canvas.drawPath(shieldPath, shieldStrokePaint);

        if (isActiveVisual) {
            // Animated checkmark draw-in
            checkPath.reset();
            checkPath.moveTo(cx - sw * 0.19f, cy + sh * 0.02f);
            checkPath.lineTo(cx - sw * 0.04f, cy + sh * 0.16f);
            checkPath.lineTo(cx + sw * 0.22f, cy - sh * 0.12f);

            if (checkDrawProgress >= 0.99f) {
                canvas.drawPath(checkPath, glyphPaint);
            } else if (checkDrawProgress > 0f) {
                checkMeasure.setPath(checkPath, false);
                partialCheckPath.reset();
                checkMeasure.getSegment(0f, checkMeasure.getLength() * checkDrawProgress, partialCheckPath, true);
                canvas.drawPath(partialCheckPath, glyphPaint);
            }
        } else {
            // Minimalist power glyph
            float powerR = sw * 0.20f;
            float glyphCy = cy + sh * 0.02f;
            arcBounds.set(cx - powerR, glyphCy - powerR, cx + powerR, glyphCy + powerR);
            canvas.drawArc(arcBounds, -52f, 284f, false, glyphPaint);
            canvas.drawLine(cx, glyphCy - powerR * 1.15f, cx, glyphCy - powerR * 0.15f, glyphPaint);
        }
    }

    private float dp(float value) {
        return value * density;
    }
}
