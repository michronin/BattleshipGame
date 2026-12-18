package com.michael.battleshipgame.game;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;
import android.view.animation.LinearInterpolator;

import java.util.Random;

/**
 * Draws the short result celebration above the game-over screen.
 *
 * <p>Confetti uses a deterministic seed so win/loss rendering is stable while
 * the animator only invalidates this view and never changes game state.</p>
 */
public final class GameOverAnimationView extends View {
    private static final int ANIMATION_DURATION_MS = 10000;
    private static final float FADE_OUT_START = 0.8f;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] confettiX = new float[42];
    private final float[] confettiStart = new float[42];
    private final float[] confettiSpeed = new float[42];
    private final float[] confettiRotation = new float[42];
    private final boolean playerWon;
    private float progress;
    private ValueAnimator animator;

    /** Creates a result animation configured for a win or loss. */
    public GameOverAnimationView(Context context, boolean playerWon) {
        super(context);
        this.playerWon = playerWon;
        setClickable(false);
        setFocusable(false);
        setElevation(24f);
        initializeConfetti();
    }

    /** Restarts the one-shot animation and hides the view when it ends. */
    public void start() {
        if (animator != null) {
            animator.cancel();
        }
        setVisibility(VISIBLE);
        setAlpha(1f);
        progress = 0f;
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(ANIMATION_DURATION_MS);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(valueAnimator -> {
            progress = (float) valueAnimator.getAnimatedValue();
            setAlpha(progress > FADE_OUT_START
                    ? (1f - progress) / (1f - FADE_OUT_START)
                    : 1f);
            invalidate();
        });
        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                setAlpha(0f);
                setVisibility(GONE);
            }
        });
        animator.start();
    }

    private void initializeConfetti() {
        Random random = new Random(playerWon ? 17 : 29);
        for (int index = 0; index < confettiX.length; index++) {
            confettiX[index] = random.nextFloat();
            confettiStart[index] = -0.2f + random.nextFloat() * 0.35f;
            confettiSpeed[index] = 0.85f + random.nextFloat() * 0.55f;
            confettiRotation[index] = random.nextFloat() * 360f;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.save();
        canvas.translate(0f, getHeight() * 0.04f);
        drawConfetti(canvas, 1f);
        drawMessage(canvas, 1f);
        canvas.restore();
    }

    private void drawConfetti(Canvas canvas, float fade) {
        int[] colors = playerWon
                ? new int[]{Color.rgb(255, 193, 7), Color.rgb(255, 224, 130), Color.rgb(255, 152, 0)}
                : new int[]{Color.rgb(198, 40, 40), Color.rgb(239, 83, 80), Color.rgb(255, 138, 128)};
        paint.setAlpha((int) (230f * fade));
        for (int index = 0; index < confettiX.length; index++) {
            float x = confettiX[index] * getWidth();
            float y = (confettiStart[index] + progress * confettiSpeed[index]) * getHeight();
            float size = 5f + (index % 3) * 2f;
            paint.setColor(colors[index % colors.length]);
            canvas.save();
            canvas.rotate(confettiRotation[index] + progress * 540f, x, y);
            canvas.drawRect(x - size, y - size / 2f, x + size, y + size / 2f, paint);
            canvas.restore();
        }
    }

    private void drawMessage(Canvas canvas, float fade) {
        float centerX = getWidth() / 2f;
        float centerY = getHeight() * 0.30f;
        paint.setAlpha((int) (245f * fade));
        paint.setColor(Color.argb(220, 20, 25, 35));
        canvas.drawCircle(centerX, centerY, getWidth() * 0.23f, paint);

        if (playerWon) {
            drawCup(canvas, centerX, centerY - 30f, fade);
        } else {
            drawSadSmiley(canvas, centerX, centerY - 18f, fade);
        }

        textPaint.setAlpha((int) (255f * fade));
        textPaint.setColor(playerWon ? Color.rgb(255, 193, 7) : Color.rgb(198, 40, 40));
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        textPaint.setTextSize(Math.max(22f, getWidth() * 0.065f));
        canvas.drawText(playerWon ? "You win!" : "You lost!", centerX,
                centerY + 145f, textPaint);
    }

    private void drawSadSmiley(Canvas canvas, float centerX, float centerY, float fade) {
        float faceRadius = 68f;
        paint.setAlpha((int) (255f * fade));
        paint.setColor(Color.rgb(198, 40, 40));
        paint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(centerX, centerY, faceRadius, paint);

        paint.setColor(Color.rgb(55, 25, 30));
        float eyeRadius = Math.max(3f, faceRadius * 0.08f);
        float eyeOffsetX = faceRadius * 0.38f;
        float eyeOffsetY = faceRadius * 0.20f;
        canvas.drawCircle(centerX - eyeOffsetX, centerY - eyeOffsetY, eyeRadius, paint);
        canvas.drawCircle(centerX + eyeOffsetX, centerY - eyeOffsetY, eyeRadius, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(3f, faceRadius * 0.09f));
        paint.setStrokeCap(Paint.Cap.ROUND);
        canvas.drawArc(
                centerX - faceRadius * 0.50f,
                centerY + faceRadius * 0.02f,
                centerX + faceRadius * 0.50f,
                centerY + faceRadius * 0.72f,
                200f,
                140f,
                false,
                paint);
        paint.setStrokeCap(Paint.Cap.BUTT);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawCup(Canvas canvas, float centerX, float centerY, float fade) {
        paint.setAlpha((int) (255f * fade));
        paint.setColor(Color.rgb(255, 193, 7));
        Path cup = new Path();
        cup.moveTo(centerX - 68f, centerY - 58f);
        cup.lineTo(centerX + 68f, centerY - 58f);
        cup.lineTo(centerX + 47f, centerY + 39f);
        cup.quadTo(centerX, centerY + 85f, centerX - 47f, centerY + 39f);
        cup.close();
        canvas.drawPath(cup, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(13f);
        canvas.drawArc(centerX - 92f, centerY - 42f, centerX - 18f, centerY + 40f,
                270f, 180f, false, paint);
        canvas.drawArc(centerX + 18f, centerY - 42f, centerX + 92f, centerY + 40f,
                90f, 180f, false, paint);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawRect(centerX - 11f, centerY + 39f, centerX + 11f, centerY + 67f, paint);
        canvas.drawRoundRect(centerX - 61f, centerY + 64f, centerX + 61f, centerY + 80f,
                4f, 4f, paint);
    }
}
